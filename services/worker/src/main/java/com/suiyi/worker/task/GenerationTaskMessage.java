package com.suiyi.worker.task;

import java.time.OffsetDateTime;

public record GenerationTaskMessage(
        String messageId,
        String eventType,
        String taskId,
        String userId,
        String taskType,
        String traceId,
        int attempt,
        int maxAttempts,
        int timeoutSeconds,
        OffsetDateTime createdAt
) {
}
