package com.suiyi.api.common.web;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

public final class RequestIdGenerator {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private RequestIdGenerator() {
    }

    public static String generate() {
        int randomSuffix = ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
        return "req_" + LocalDateTime.now(SERVER_ZONE).format(FORMATTER) + randomSuffix;
    }
}
