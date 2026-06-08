package com.suiyi.api.files;

import com.suiyi.api.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping("/api/v1/app/files/upload-token")
    public ApiResponse<FileUploadTokenResponse> createUploadToken(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody FileUploadTokenRequest request
    ) {
        return ApiResponse.success(fileService.createUploadToken(authorization, idempotencyKey, request));
    }

    @PostMapping("/api/v1/app/files/complete")
    public ApiResponse<FileCompleteResponse> completeFileUpload(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody FileCompleteRequest request
    ) {
        return ApiResponse.success(fileService.completeFileUpload(authorization, idempotencyKey, request));
    }

    @GetMapping("/api/v1/app/files/{fileId}/download-url")
    public ApiResponse<FileDownloadUrlResponse> createDownloadUrl(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String fileId,
            @RequestParam(defaultValue = "original") String variant
    ) {
        return ApiResponse.success(fileService.createDownloadUrl(authorization, fileId, variant));
    }

    @DeleteMapping("/api/v1/app/files/{fileId}")
    public ApiResponse<DeleteFileResponse> deleteFile(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String fileId,
            @RequestBody DeleteFileRequest request
    ) {
        return ApiResponse.success(fileService.deleteFile(authorization, fileId, request));
    }
}

record FileUploadTokenRequest(
        @NotBlank String fileType,
        @NotBlank String mimeType,
        @Positive long sizeBytes,
        @NotBlank String checksum,
        Integer width,
        Integer height,
        Long durationMs
) {
}

record FileUploadTokenResponse(
        String fileId,
        String bucket,
        String objectKey,
        String uploadUrl,
        Map<String, String> headers,
        OffsetDateTime expiresAt
) {
}

record FileCompleteRequest(
        @NotBlank String fileId,
        @NotBlank String checksum,
        @Positive long sizeBytes,
        @NotNull OffsetDateTime takenAt
) {
}

record FileCompleteResponse(
        String fileId,
        String storageStatus,
        String thumbnailFileId,
        OffsetDateTime downloadUrlExpiresAt
) {
}

record FileDownloadUrlResponse(
        String fileId,
        String downloadUrl,
        OffsetDateTime expiresAt
) {
}

record DeleteFileRequest(
        Boolean confirm
) {
}

record DeleteFileResponse(
        String fileId,
        OffsetDateTime deletedAt
) {
}
