package com.suiyi.api.files;

import java.util.Collection;
import java.util.Optional;

interface FileRepository {
    Optional<StoredFile> findById(String fileId);

    default Optional<StoredFile> findPendingByIdForUser(String fileId, String userId) {
        return findById(fileId)
                .filter(file -> userId.equals(file.userId))
                .filter(file -> "uploading".equals(file.storageStatus))
                .filter(file -> file.deletedAt == null);
    }

    default Optional<StoredFile> findAvailableByIdForUser(String fileId, String userId) {
        return findById(fileId)
                .filter(file -> userId.equals(file.userId))
                .filter(file -> "available".equals(file.storageStatus))
                .filter(file -> file.deletedAt == null);
    }

    Optional<StoredFile> findByIdempotencyScope(String idempotencyScope);

    Collection<StoredFile> findAll();

    void save(StoredFile file);

    default void saveCreatedFile(StoredFile file, String idempotencyScope) {
        save(file);
        saveIdempotencyMapping(idempotencyScope, file.fileId);
    }

    void saveIdempotencyMapping(String idempotencyScope, String fileId);
}
