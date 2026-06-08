package com.suiyi.api.files;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.exception.BusinessException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class FileService {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String PRIVATE_BUCKET = "suiyi-private-dev";
    private static final long MAX_PHOTO_SIZE_BYTES = 30L * 1024L * 1024L;
    private static final long MAX_AUDIO_SIZE_BYTES = 50L * 1024L * 1024L;
    private static final Map<String, List<String>> ALLOWED_MIME_TYPES = Map.of(
            "photo", List.of("image/jpeg", "image/png", "image/heic", "image/webp"),
            "audio", List.of("audio/mpeg", "audio/mp4", "audio/aac", "audio/wav")
    );
    private static final Map<String, Long> MAX_SIZE_BYTES_BY_FILE_TYPE = Map.of(
            "photo", MAX_PHOTO_SIZE_BYTES,
            "audio", MAX_AUDIO_SIZE_BYTES
    );

    private final FileRepository fileRepository;

    public FileService() {
        this(new InMemoryFileRepository());
    }

    @Autowired
    public FileService(FileRepository fileRepository) {
        this.fileRepository = fileRepository;
    }

    public FileUploadTokenResponse createUploadToken(
            String authorization,
            String idempotencyKey,
            FileUploadTokenRequest request
    ) {
        validateUploadTokenRequest(request);

        String userId = currentUserId();
        String idempotencyScope = userId + ":" + idempotencyKey;
        StoredFile existingFile = fileRepository.findByIdempotencyScope(idempotencyScope).orElse(null);
        if (existingFile != null) {
            return toUploadTokenResponse(existingFile);
        }

        String fileId = UUID.randomUUID().toString();
        String objectKey = "users/%s/%s/%s".formatted(userId, request.fileType(), fileId);
        OffsetDateTime expiresAt = OffsetDateTime.now(SERVER_ZONE).plusMinutes(15);
        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);

        // 文件创建和幂等映射必须走同一个仓储入口，后续 JDBC 落库时才能保持原子性。
        StoredFile file = new StoredFile(
                fileId,
                userId,
                PRIVATE_BUCKET,
                objectKey,
                toDatabaseFileType(request.fileType()),
                request.mimeType(),
                request.sizeBytes(),
                request.width(),
                request.height(),
                request.durationMs(),
                null,
                null,
                "uploading",
                request.checksum(),
                expiresAt,
                now,
                now,
                null
        );
        fileRepository.saveCreatedFile(file, idempotencyScope);

        return toUploadTokenResponse(file);
    }

    public FileCompleteResponse completeFileUpload(
            String authorization,
            String idempotencyKey,
            FileCompleteRequest request
    ) {
        StoredFile pendingFile = fileRepository.findPendingByIdForUser(request.fileId(), currentUserId()).orElse(null);
        if (pendingFile == null
                || pendingFile.uploadExpiresAt == null
                || pendingFile.uploadExpiresAt.isBefore(OffsetDateTime.now(SERVER_ZONE))
                || pendingFile.sizeBytes != request.sizeBytes()
                || !pendingFile.checksum.equals(request.checksum())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "file.upload_not_completed", "文件上传未完成或校验失败");
        }

        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        pendingFile.storageStatus = "available";
        pendingFile.takenAt = request.takenAt();
        pendingFile.updatedAt = now;
        fileRepository.save(pendingFile);

        return new FileCompleteResponse(
                request.fileId(),
                "available",
                null,
                OffsetDateTime.now(SERVER_ZONE).plusMinutes(10)
        );
    }

    public FileDownloadUrlResponse createDownloadUrl(String authorization, String fileId, String variant) {
        if (fileId == null || fileId.isBlank() || variant == null || variant.isBlank()) {
            throw invalidRequest();
        }
        if (!List.of("original", "thumbnail").contains(variant)) {
            throw invalidRequest();
        }

        String userId = currentUserId();
        StoredFile availableFile = fileRepository.findAvailableByIdForUser(fileId, userId).orElse(null);
        if (availableFile != null) {
            OffsetDateTime expiresAt = OffsetDateTime.now(SERVER_ZONE).plusMinutes(10);
            return new FileDownloadUrlResponse(
                    fileId,
                    "https://download.suiyi.local/%s/%s?variant=%s".formatted(availableFile.bucket, availableFile.objectKey, variant),
                    expiresAt
            );
        }

        StoredFile pendingFile = fileRepository.findPendingByIdForUser(fileId, userId).orElse(null);
        if (pendingFile != null) {
            throw uploadNotCompleted();
        }
        throw notFound();
    }

    public synchronized DeleteFileResponse deleteFile(String authorization, String fileId, DeleteFileRequest request) {
        if (fileId == null || fileId.isBlank() || request == null || !Boolean.TRUE.equals(request.confirm())) {
            throw invalidRequest();
        }

        StoredFile availableFile = fileRepository.findAvailableByIdForUser(fileId, currentUserId()).orElse(null);
        if (availableFile == null) {
            throw notFound();
        }

        OffsetDateTime deletedAt = OffsetDateTime.now(SERVER_ZONE);
        availableFile.storageStatus = "deleted";
        availableFile.updatedAt = deletedAt;
        availableFile.deletedAt = deletedAt;
        fileRepository.save(availableFile);
        return new DeleteFileResponse(fileId, deletedAt);
    }

    public void validateAvailableFilesForCurrentUser(List<String> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return;
        }

        for (String fileId : fileIds) {
            if (fileId == null || fileId.isBlank()) {
                throw invalidRequest();
            }

            String userId = currentUserId();
            StoredFile availableFile = fileRepository.findAvailableByIdForUser(fileId, userId).orElse(null);
            if (availableFile != null) {
                continue;
            }

            StoredFile pendingFile = fileRepository.findPendingByIdForUser(fileId, userId).orElse(null);
            if (pendingFile != null) {
                throw uploadNotCompleted();
            }
            throw notFound();
        }
    }

    private void validateUploadTokenRequest(FileUploadTokenRequest request) {
        List<String> allowedMimeTypes = ALLOWED_MIME_TYPES.get(request.fileType());
        if (allowedMimeTypes == null || !allowedMimeTypes.contains(request.mimeType())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "file.mime_not_allowed", "文件类型暂不支持");
        }

        Long maxSizeBytes = MAX_SIZE_BYTES_BY_FILE_TYPE.get(request.fileType());
        if (maxSizeBytes == null || request.sizeBytes() > maxSizeBytes) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "file.size_exceeded", "文件大小超过限制");
        }
    }

    private BusinessException invalidRequest() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "common.invalid_request", "请求参数不合法");
    }

    private BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "common.not_found", "资源不存在或已删除");
    }

    private BusinessException uploadNotCompleted() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "file.upload_not_completed", "文件上传未完成或校验失败");
    }

    private String currentUserId() {
        return AuthContext.currentUserRequired().userId();
    }

    static String toDatabaseFileType(String fileType) {
        return switch (fileType) {
            case "photo" -> "image";
            case "audio" -> "audio";
            default -> fileType;
        };
    }

    private FileUploadTokenResponse toUploadTokenResponse(StoredFile file) {
        return new FileUploadTokenResponse(
                file.fileId,
                file.bucket,
                file.objectKey,
                "https://upload.suiyi.local/%s/%s".formatted(file.bucket, file.objectKey),
                Map.of("Content-Type", file.mimeType),
                file.uploadExpiresAt
        );
    }
}
