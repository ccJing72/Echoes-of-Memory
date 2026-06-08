package com.suiyi.worker.task;

public record GenerationTaskResult(
        String taskId,
        GenerationTaskStatus status,
        String errorCode,
        String errorMessage,
        boolean retryable
) {
    public static GenerationTaskResult succeeded(String taskId) {
        return new GenerationTaskResult(taskId, GenerationTaskStatus.SUCCEEDED, null, null, false);
    }

    public static GenerationTaskResult failed(String taskId, String errorCode, String errorMessage, boolean retryable) {
        return new GenerationTaskResult(taskId, GenerationTaskStatus.FAILED, errorCode, errorMessage, retryable);
    }
}
