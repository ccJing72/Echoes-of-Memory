package com.suiyi.worker.task;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GenerationTaskStatusTest {

    @Test
    void shouldExposeDatabaseAlignedStatusValues() {
        assertThat(GenerationTaskStatus.values())
                .extracting(GenerationTaskStatus::wireValue)
                .containsExactly(
                        "pending",
                        "queued",
                        "processing",
                        "retrying",
                        "succeeded",
                        "failed",
                        "cancelled",
                        "timeout"
                );
    }

    @Test
    void shouldValidateMinimalStateTransitions() {
        assertThat(GenerationTaskStatus.QUEUED.canTransitionTo(GenerationTaskStatus.PROCESSING)).isTrue();
        assertThat(GenerationTaskStatus.PROCESSING.canTransitionTo(GenerationTaskStatus.SUCCEEDED)).isTrue();
        assertThat(GenerationTaskStatus.PROCESSING.canTransitionTo(GenerationTaskStatus.FAILED)).isTrue();
        assertThat(GenerationTaskStatus.SUCCEEDED.canTransitionTo(GenerationTaskStatus.PROCESSING)).isFalse();
    }
}
