package com.suiyi.api.common.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class DevUserIds {

    private static final String NAMESPACE = "suiyi-dev-user:";

    public static final String DEFAULT_USER_KEY = "test-user";
    public static final String DEFAULT_USER_ID = stableUserId(DEFAULT_USER_KEY);

    private DevUserIds() {
    }

    public static String stableUserId(String userKey) {
        return UUID.nameUUIDFromBytes((NAMESPACE + userKey).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
