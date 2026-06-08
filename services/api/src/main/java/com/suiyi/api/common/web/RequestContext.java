package com.suiyi.api.common.web;

public final class RequestContext {

    private static final ThreadLocal<String> REQUEST_ID_HOLDER = new ThreadLocal<>();

    private RequestContext() {
    }

    public static void setRequestId(String requestId) {
        REQUEST_ID_HOLDER.set(requestId);
    }

    public static String currentRequestId() {
        String requestId = REQUEST_ID_HOLDER.get();
        if (requestId == null || requestId.isBlank()) {
            return RequestIdGenerator.generate();
        }
        return requestId;
    }

    public static void clear() {
        REQUEST_ID_HOLDER.remove();
    }
}
