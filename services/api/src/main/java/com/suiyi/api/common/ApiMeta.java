package com.suiyi.api.common;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record ApiMeta(
        String requestId,
        OffsetDateTime serverTime
) {
    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");

    public static ApiMeta now(String requestId) {
        return new ApiMeta(requestId, OffsetDateTime.now(SERVER_ZONE));
    }
}
