package com.suiyi.api.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.suiyi.api.common.web.RequestContext;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        ApiError error,
        ApiMeta meta
) {
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, data, null, ApiMeta.now(RequestContext.currentRequestId()));
    }

    public static ApiResponse<Void> failure(String code, String message) {
        return new ApiResponse<>(false, null, ApiError.of(code, message), ApiMeta.now(RequestContext.currentRequestId()));
    }
}
