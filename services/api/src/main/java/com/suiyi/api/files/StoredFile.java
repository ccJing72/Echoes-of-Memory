package com.suiyi.api.files;

import java.time.OffsetDateTime;

final class StoredFile {
    final String fileId;
    final String userId;
    final String bucket;
    final String objectKey;
    final String fileType;
    final String mimeType;
    final long sizeBytes;
    final Integer width;
    final Integer height;
    final Long durationMs;
    OffsetDateTime takenAt;
    String thumbnailFileId;
    String storageStatus;
    final String checksum;
    final OffsetDateTime uploadExpiresAt;
    final OffsetDateTime createdAt;
    OffsetDateTime updatedAt;
    OffsetDateTime deletedAt;

    StoredFile(
            String fileId,
            String userId,
            String bucket,
            String objectKey,
            String fileType,
            String mimeType,
            long sizeBytes,
            Integer width,
            Integer height,
            Long durationMs,
            OffsetDateTime takenAt,
            String thumbnailFileId,
            String storageStatus,
            String checksum,
            OffsetDateTime uploadExpiresAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime deletedAt
    ) {
        this.fileId = fileId;
        this.userId = userId;
        this.bucket = bucket;
        this.objectKey = objectKey;
        this.fileType = fileType;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.width = width;
        this.height = height;
        this.durationMs = durationMs;
        this.takenAt = takenAt;
        this.thumbnailFileId = thumbnailFileId;
        this.storageStatus = storageStatus;
        this.checksum = checksum;
        this.uploadExpiresAt = uploadExpiresAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
    }
}
