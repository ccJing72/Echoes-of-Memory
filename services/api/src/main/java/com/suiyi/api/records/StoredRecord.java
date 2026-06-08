package com.suiyi.api.records;

import java.time.OffsetDateTime;
import java.util.List;

final class StoredRecord {
    final String recordId;
    final String userId;
    final String type;
    String status;
    String textContent;
    List<String> fileIds;
    String locationId;
    OffsetDateTime occurredAt;
    final OffsetDateTime createdAt;
    OffsetDateTime updatedAt;
    OffsetDateTime deletedAt;

    StoredRecord(
            String recordId,
            String userId,
            String type,
            String status,
            String textContent,
            List<String> fileIds,
            String locationId,
            OffsetDateTime occurredAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime deletedAt
    ) {
        this.recordId = recordId;
        this.userId = userId;
        this.type = type;
        this.status = status;
        this.textContent = textContent;
        this.fileIds = fileIds;
        this.locationId = locationId;
        this.occurredAt = occurredAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
    }
}
