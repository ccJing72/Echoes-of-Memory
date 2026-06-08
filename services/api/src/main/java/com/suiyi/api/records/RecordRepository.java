package com.suiyi.api.records;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

interface RecordRepository {
    Optional<StoredRecord> findById(String recordId);

    default Optional<StoredRecord> findActiveByIdForUser(String recordId, String userId) {
        return findById(recordId)
                .filter(record -> userId.equals(record.userId))
                .filter(RecordRepository::isActive);
    }

    Optional<StoredRecord> findByIdempotencyScope(String idempotencyScope);

    Collection<StoredRecord> findAll();

    default List<StoredRecord> findActiveRecordsForUser(
            String userId,
            String type,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            OffsetDateTime cursorOccurredAt,
            String cursorRecordId,
            int limit
    ) {
        return findAll().stream()
                .filter(record -> userId.equals(record.userId))
                .filter(RecordRepository::isActive)
                .filter(record -> type == null || type.isBlank() || type.equals(record.type))
                .filter(record -> startAt == null || !record.occurredAt.isBefore(startAt))
                .filter(record -> endAt == null || !record.occurredAt.isAfter(endAt))
                .sorted(recordOrder())
                .filter(record -> cursorOccurredAt == null || isAfterCursor(record, cursorOccurredAt, cursorRecordId))
                .limit(limit)
                .toList();
    }

    void save(StoredRecord record);

    default void saveCreatedRecord(StoredRecord record, String idempotencyScope) {
        save(record);
        saveIdempotencyMapping(idempotencyScope, record.recordId);
    }

    void saveIdempotencyMapping(String idempotencyScope, String recordId);

    private static boolean isActive(StoredRecord record) {
        return "active".equals(record.status) && record.deletedAt == null;
    }

    private static Comparator<StoredRecord> recordOrder() {
        return Comparator.comparing((StoredRecord record) -> record.occurredAt)
                .thenComparing(record -> record.recordId)
                .reversed();
    }

    private static boolean isAfterCursor(StoredRecord record, OffsetDateTime cursorOccurredAt, String cursorRecordId) {
        int occurredAtComparison = record.occurredAt.compareTo(cursorOccurredAt);
        if (occurredAtComparison != 0) {
            return occurredAtComparison < 0;
        }
        return cursorRecordId != null && record.recordId.compareTo(cursorRecordId) < 0;
    }
}
