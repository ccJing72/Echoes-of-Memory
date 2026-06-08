package com.suiyi.api.records;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!db")
class InMemoryRecordRepository implements RecordRepository {

    private final ConcurrentMap<String, StoredRecord> recordsById = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> recordIdsByIdempotencyScope = new ConcurrentHashMap<>();

    @Override
    public Optional<StoredRecord> findById(String recordId) {
        return Optional.ofNullable(recordsById.get(recordId));
    }

    @Override
    public Optional<StoredRecord> findByIdempotencyScope(String idempotencyScope) {
        String recordId = recordIdsByIdempotencyScope.get(idempotencyScope);
        if (recordId == null) {
            return Optional.empty();
        }
        return findById(recordId);
    }

    @Override
    public Collection<StoredRecord> findAll() {
        return recordsById.values();
    }

    @Override
    public void save(StoredRecord record) {
        recordsById.put(record.recordId, record);
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String recordId) {
        recordIdsByIdempotencyScope.put(idempotencyScope, recordId);
    }
}
