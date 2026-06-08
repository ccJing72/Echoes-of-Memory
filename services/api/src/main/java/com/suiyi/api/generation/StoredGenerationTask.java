package com.suiyi.api.generation;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

final class StoredGenerationTask {
    final String taskId;
    final String userId;
    final String taskType;
    final String style;
    String status;
    final LocalDate startDate;
    final LocalDate endDate;
    final List<String> recordIds;
    final List<String> fileIds;
    final List<String> locationIds;
    int progress;
    final boolean quotaCharged;
    final String idempotencyKey;
    final OffsetDateTime queuedAt;
    String errorCode;
    String errorMessage;
    String resultMemoryId;

    StoredGenerationTask(
            String taskId,
            String userId,
            String taskType,
            String style,
            String status,
            LocalDate startDate,
            LocalDate endDate,
            List<String> recordIds,
            List<String> fileIds,
            List<String> locationIds,
            int progress,
            boolean quotaCharged,
            String idempotencyKey,
            OffsetDateTime queuedAt,
            String errorCode,
            String errorMessage,
            String resultMemoryId
    ) {
        this.taskId = taskId;
        this.userId = userId;
        this.taskType = taskType;
        this.style = style;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.recordIds = safeList(recordIds);
        this.fileIds = safeList(fileIds);
        this.locationIds = safeList(locationIds);
        this.progress = progress;
        this.quotaCharged = quotaCharged;
        this.idempotencyKey = idempotencyKey;
        this.queuedAt = queuedAt;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.resultMemoryId = resultMemoryId;
    }

    private static List<String> safeList(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
