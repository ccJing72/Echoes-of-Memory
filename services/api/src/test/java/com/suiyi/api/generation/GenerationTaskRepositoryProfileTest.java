package com.suiyi.api.generation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;

class GenerationTaskRepositoryProfileTest {

    @Test
    void repositoriesShouldBeIsolatedByDatabaseProfile() {
        assertProfile(InMemoryGenerationTaskRepository.class, "!db");
        assertProfile(JdbcGenerationTaskRepository.class, "db");
    }

    private static void assertProfile(Class<?> type, String... expectedProfiles) {
        Profile profile = type.getAnnotation(Profile.class);
        assertArrayEquals(expectedProfiles, profile.value());
    }
}
