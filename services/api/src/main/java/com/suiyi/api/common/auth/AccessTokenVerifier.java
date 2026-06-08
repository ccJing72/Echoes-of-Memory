package com.suiyi.api.common.auth;

import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class AccessTokenVerifier {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ACCESS_TOKEN_PREFIX = "access_";
    private static final String TEST_ACCESS_TOKEN = "access_test-token";
    private static final String USER_ACCESS_TOKEN_PREFIX = "access_user_";
    private static final Pattern TEST_USER_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    public Optional<AuthenticatedUser> verify(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }

        String accessToken = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (!accessToken.startsWith(ACCESS_TOKEN_PREFIX) || accessToken.length() == ACCESS_TOKEN_PREFIX.length()) {
            return Optional.empty();
        }

        if (TEST_ACCESS_TOKEN.equals(accessToken)) {
            return Optional.of(new AuthenticatedUser(DevUserIds.DEFAULT_USER_ID, accessToken));
        }
        if (accessToken.startsWith(USER_ACCESS_TOKEN_PREFIX)) {
            String userKey = accessToken.substring(USER_ACCESS_TOKEN_PREFIX.length());
            if (!TEST_USER_ID_PATTERN.matcher(userKey).matches()) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(DevUserIds.stableUserId(userKey), accessToken));
        }

        return Optional.empty();
    }
}
