package com.suiyi.api.common.auth;

public record AuthenticatedUser(
        String userId,
        String accessToken
) {
}
