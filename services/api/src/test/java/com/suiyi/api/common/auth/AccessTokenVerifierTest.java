package com.suiyi.api.common.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessTokenVerifierTest {

    private final AccessTokenVerifier verifier = new AccessTokenVerifier();

    @Test
    void shouldReturnUuidCompatibleUserIdForDefaultDevToken() {
        Optional<AuthenticatedUser> authenticatedUser = verifier.verify("Bearer access_test-token");

        assertTrue(authenticatedUser.isPresent());
        assertDoesNotThrow(() -> UUID.fromString(authenticatedUser.get().userId()));
    }

    @Test
    void shouldReturnStableUuidCompatibleUserIdForNamedDevToken() {
        Optional<AuthenticatedUser> firstUser = verifier.verify("Bearer access_user_other-user");
        Optional<AuthenticatedUser> secondUser = verifier.verify("Bearer access_user_other-user");
        Optional<AuthenticatedUser> defaultUser = verifier.verify("Bearer access_test-token");

        assertTrue(firstUser.isPresent());
        assertTrue(secondUser.isPresent());
        assertTrue(defaultUser.isPresent());
        assertDoesNotThrow(() -> UUID.fromString(firstUser.get().userId()));
        assertEquals(firstUser.get().userId(), secondUser.get().userId());
        assertNotEquals(defaultUser.get().userId(), firstUser.get().userId());
    }

    @Test
    void shouldRejectUnsafeNamedDevToken() {
        Optional<AuthenticatedUser> authenticatedUser = verifier.verify("Bearer access_user_../private");

        assertTrue(authenticatedUser.isEmpty());
    }

    @Test
    void shouldRejectTooLongNamedDevToken() {
        Optional<AuthenticatedUser> authenticatedUser = verifier.verify("Bearer access_user_" + "a".repeat(65));

        assertTrue(authenticatedUser.isEmpty());
    }

    @Test
    void shouldRejectUnknownDevAccessToken() {
        Optional<AuthenticatedUser> authenticatedUser = verifier.verify("Bearer access_anything");

        assertTrue(authenticatedUser.isEmpty());
    }
}
