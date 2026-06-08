package com.suiyi.worker.common;

public record WorkerResponse<T>(
        boolean success,
        T data,
        WorkerMeta meta
) {
    public static <T> WorkerResponse<T> success(T data) {
        return new WorkerResponse<>(true, data, WorkerMeta.now());
    }
}
