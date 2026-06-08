package com.suiyi.api.records;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;

class RecordRepositoryProfileTest {

    @Test
    void repositoriesShouldBeIsolatedByDatabaseProfile() {
        assertProfile(InMemoryRecordRepository.class, "!db");
        assertProfile(JdbcRecordRepository.class, "db");
    }

    private static void assertProfile(Class<?> type, String... expectedProfiles) {
        Profile profile = type.getAnnotation(Profile.class);
        assertArrayEquals(expectedProfiles, profile.value());
    }
}
