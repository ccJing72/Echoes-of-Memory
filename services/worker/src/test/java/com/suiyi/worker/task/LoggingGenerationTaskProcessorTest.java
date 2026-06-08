package com.suiyi.worker.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class LoggingGenerationTaskProcessorTest {

    @Test
    void shouldReturnSucceededResultForValidTestMessage() {
        GenerationTaskMessage message = new GenerationTaskMessage(
                "redis-stream-id",
                "generation.memory.create",
                "task-001",
                "user-001",
                "memory_text_image",
                "trace-001",
                1,
                3,
                120,
                OffsetDateTime.parse("2026-06-04T12:00:00+08:00")
        );
        GenerationTaskProcessor processor = new LoggingGenerationTaskProcessor();

        GenerationTaskResult result = processor.process(message);

        assertThat(result.taskId()).isEqualTo("task-001");
        assertThat(result.status()).isEqualTo(GenerationTaskStatus.SUCCEEDED);
        assertThat(result.retryable()).isFalse();
    }
}
