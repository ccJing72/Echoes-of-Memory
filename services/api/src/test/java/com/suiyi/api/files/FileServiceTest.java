package com.suiyi.api.files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suiyi.api.common.auth.AuthenticatedUser;
import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.exception.BusinessException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FileServiceTest {

    private final FileService fileService = new FileService();

    @BeforeEach
    void setUp() {
        AuthContext.clear();
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void shouldRejectCreateUploadTokenWithoutAuthContext() {
        BusinessException exception = assertThrows(BusinessException.class, () -> fileService.createUploadToken(
                "Bearer access_test-token",
                "file-upload-without-auth-context",
                new FileUploadTokenRequest("photo", "image/jpeg", 204800, "sha256-demo", 1280, 960, null)
        ));

        assertEquals("common.unauthorized", exception.code());
    }

    @Test
    void shouldMapAppPhotoTypeToDatabaseImageType() {
        assertEquals("image", FileService.toDatabaseFileType("photo"));
        assertEquals("audio", FileService.toDatabaseFileType("audio"));
    }

    @Test
    void shouldSaveUploadTokenThroughRepositoryAtomicCreate() {
        CapturingFileRepository repository = new CapturingFileRepository();
        FileService service = new FileService(repository);
        AuthContext.setCurrentUser(new AuthenticatedUser("22222222-2222-2222-2222-222222222222", "access_test-token"));

        FileUploadTokenResponse response = service.createUploadToken(
                "Bearer access_test-token",
                "file-upload-atomic",
                new FileUploadTokenRequest("photo", "image/jpeg", 204800, "sha256-demo", 1280, 960, null)
        );

        assertEquals("22222222-2222-2222-2222-222222222222:file-upload-atomic", repository.savedScope);
        assertEquals(response.fileId(), repository.savedFile.fileId);
        assertEquals("image", repository.savedFile.fileType);
        assertEquals("uploading", repository.savedFile.storageStatus);
        assertEquals(response.expiresAt(), repository.savedFile.uploadExpiresAt);
        assertTrue(repository.savedFile.objectKey.contains("/photo/"));
    }

    @Test
    void shouldCompletePendingFileThroughRepositorySave() {
        CapturingFileRepository repository = new CapturingFileRepository();
        FileService service = new FileService(repository);
        AuthContext.setCurrentUser(new AuthenticatedUser("22222222-2222-2222-2222-222222222222", "access_test-token"));
        repository.file = storedFile("uploading", null, OffsetDateTime.now().plusMinutes(10), null);

        FileCompleteResponse response = service.completeFileUpload(
                "Bearer access_test-token",
                "file-complete-repository",
                new FileCompleteRequest(
                        "11111111-1111-1111-1111-111111111111",
                        "sha256-demo",
                        204800,
                        OffsetDateTime.parse("2026-06-04T18:20:00+08:00")
                )
        );

        assertEquals("available", response.storageStatus());
        assertEquals("available", repository.savedFile.storageStatus);
        assertEquals(OffsetDateTime.parse("2026-06-04T18:20:00+08:00"), repository.savedFile.takenAt);
    }

    @Test
    void shouldRejectPendingFileWithoutUploadExpiration() {
        CapturingFileRepository repository = new CapturingFileRepository();
        FileService service = new FileService(repository);
        AuthContext.setCurrentUser(new AuthenticatedUser("22222222-2222-2222-2222-222222222222", "access_test-token"));
        repository.file = storedFile("uploading", null, null, null);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.completeFileUpload(
                "Bearer access_test-token",
                "file-complete-missing-expiration",
                new FileCompleteRequest(
                        "11111111-1111-1111-1111-111111111111",
                        "sha256-demo",
                        204800,
                        OffsetDateTime.parse("2026-06-04T18:20:00+08:00")
                )
        ));

        assertEquals("file.upload_not_completed", exception.code());
    }

    @Test
    void shouldSoftDeleteAvailableFileThroughRepositorySave() {
        CapturingFileRepository repository = new CapturingFileRepository();
        FileService service = new FileService(repository);
        AuthContext.setCurrentUser(new AuthenticatedUser("22222222-2222-2222-2222-222222222222", "access_test-token"));
        repository.file = storedFile("available", OffsetDateTime.parse("2026-06-04T18:20:00+08:00"), null, null);

        DeleteFileResponse response = service.deleteFile(
                "Bearer access_test-token",
                "11111111-1111-1111-1111-111111111111",
                new DeleteFileRequest(true)
        );

        assertEquals("11111111-1111-1111-1111-111111111111", response.fileId());
        assertEquals("deleted", repository.savedFile.storageStatus);
        assertEquals(response.deletedAt(), repository.savedFile.deletedAt);
    }

    private static StoredFile storedFile(
            String storageStatus,
            OffsetDateTime takenAt,
            OffsetDateTime uploadExpiresAt,
            OffsetDateTime deletedAt
    ) {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-06-04T18:00:00+08:00");
        return new StoredFile(
                "11111111-1111-1111-1111-111111111111",
                "22222222-2222-2222-2222-222222222222",
                "suiyi-private-dev",
                "users/22222222-2222-2222-2222-222222222222/photo/11111111-1111-1111-1111-111111111111",
                "image",
                "image/jpeg",
                204800,
                1280,
                960,
                null,
                takenAt,
                null,
                storageStatus,
                "sha256-demo",
                uploadExpiresAt,
                createdAt,
                createdAt,
                deletedAt
        );
    }

    private static final class CapturingFileRepository implements FileRepository {
        private StoredFile file;
        private StoredFile savedFile;
        private String savedScope;

        @Override
        public Optional<StoredFile> findById(String fileId) {
            return Optional.ofNullable(file).filter(value -> value.fileId.equals(fileId));
        }

        @Override
        public Optional<StoredFile> findByIdempotencyScope(String idempotencyScope) {
            return Optional.empty();
        }

        @Override
        public Collection<StoredFile> findAll() {
            return file == null ? java.util.List.of() : java.util.List.of(file);
        }

        @Override
        public void save(StoredFile file) {
            this.file = file;
            this.savedFile = file;
        }

        @Override
        public void saveCreatedFile(StoredFile file, String idempotencyScope) {
            save(file);
            this.savedScope = idempotencyScope;
        }

        @Override
        public void saveIdempotencyMapping(String idempotencyScope, String fileId) {
            this.savedScope = idempotencyScope;
        }
    }
}
