package com.suiyi.worker.common;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

public record WorkerMeta(
        String requestId,
        OffsetDateTime serverTime
) {
    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");

    public static WorkerMeta now() {
        return new WorkerMeta("req_" + UUID.randomUUID(), OffsetDateTime.now(SERVER_ZONE));
    }
}
