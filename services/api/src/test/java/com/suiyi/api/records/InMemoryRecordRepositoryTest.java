package com.suiyi.api.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class InMemoryRecordRepositoryTest {

    private final RecordRepository repository = new InMemoryRecordRepository();

    @Test
    void shouldStoreRecordAndIdempotencyMapping() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        StoredRecord record = new StoredRecord(
                "record-id",
                "user-id",
                "text",
                "active",
                "今天傍晚的风很舒服。",
                List.of("file-id"),
                "location-id",
                now,
                now,
                now,
                null
        );

        repository.save(record);
        repository.saveIdempotencyMapping("user-id:record-create-1", record.recordId);

        assertEquals(record.recordId, repository.findById("record-id").orElseThrow().recordId);
        assertEquals(record.recordId, repository.findByIdempotencyScope("user-id:record-create-1").orElseThrow().recordId);
    }

    @Test
    void shouldReturnEmptyWhenIdempotencyMappingPointsToMissingRecord() {
        repository.saveIdempotencyMapping("user-id:missing-record", "missing-record-id");

        assertTrue(repository.findByIdempotencyScope("user-id:missing-record").isEmpty());
    }
}
