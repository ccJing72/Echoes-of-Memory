package com.suiyi.api.files;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;

class FileRepositoryProfileTest {

    @Test
    void repositoriesShouldBeIsolatedByDatabaseProfile() {
        assertProfile(InMemoryFileRepository.class, "!db");
        assertProfile(JdbcFileRepository.class, "db");
    }

    private static void assertProfile(Class<?> type, String... expectedProfiles) {
        Profile profile = type.getAnnotation(Profile.class);
        assertArrayEquals(expectedProfiles, profile.value());
    }
}
