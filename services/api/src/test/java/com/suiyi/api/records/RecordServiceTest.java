package com.suiyi.api.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.auth.AuthenticatedUser;
import com.suiyi.api.common.exception.BusinessException;
import com.suiyi.api.files.FileService;
import com.suiyi.api.locations.LocationService;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecordServiceTest {

    private final RecordService recordService = new RecordService(new FileService(), new LocationService());

    @BeforeEach
    void setUp() {
        AuthContext.clear();
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void shouldRejectCreateRecordWithoutAuthContext() {
        BusinessException exception = assertThrows(BusinessException.class, () -> recordService.createRecord(
                "Bearer access_test-token",
                "record-create-without-auth-context",
                new CreateRecordRequest("text", "今天傍晚的风很舒服。", List.of(), null, OffsetDateTime.parse("2026-06-04T18:30:00+08:00"))
        ));

        assertEquals("common.unauthorized", exception.code());
    }

    @Test
    void shouldSaveRecordAfterUpdateWhenRepositoryReturnsSnapshots() {
        SnapshotRecordRepository repository = new SnapshotRecordRepository();
        RecordService service = new RecordService(new FileService(), new LocationService(), repository);
        OffsetDateTime occurredAt = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        repository.save(new StoredRecord(
                "record-id",
                "user-id",
                "text",
                "active",
                "更新前",
                List.of(),
                null,
                occurredAt,
                occurredAt,
                occurredAt,
                null
        ));
        AuthContext.setCurrentUser(new AuthenticatedUser("user-id", "access_test-token"));

        service.updateRecord(
                "Bearer access_test-token",
                "record-id",
                new UpdateRecordRequest("更新后", null, false, null, null)
        );

        assertEquals("更新后", repository.storedRecord("record-id").textContent);
    }

    @Test
    void shouldSaveRecordAfterDeleteWhenRepositoryReturnsSnapshots() {
        SnapshotRecordRepository repository = new SnapshotRecordRepository();
        RecordService service = new RecordService(new FileService(), new LocationService(), repository);
        OffsetDateTime occurredAt = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        repository.save(new StoredRecord(
                "record-id",
                "user-id",
                "text",
                "active",
                "待删除",
                List.of(),
                null,
                occurredAt,
                occurredAt,
                occurredAt,
                null
        ));
        AuthContext.setCurrentUser(new AuthenticatedUser("user-id", "access_test-token"));

        service.deleteRecord(
                "Bearer access_test-token",
                "record-id",
                new DeleteRecordRequest(true)
        );

        assertEquals("deleted", repository.storedRecord("record-id").status);
    }

    @Test
    void shouldUseAtomicCreateRepositoryMethodForNewRecords() {
        AtomicCreateRecordRepository repository = new AtomicCreateRecordRepository();
        RecordService service = new RecordService(new FileService(), new LocationService(), repository);
        AuthContext.setCurrentUser(new AuthenticatedUser("user-id", "access_test-token"));

        CreateRecordResponse response = service.createRecord(
                "Bearer access_test-token",
                "record-create-atomic",
                new CreateRecordRequest("text", "今天傍晚的风很舒服。", List.of(), null, OffsetDateTime.parse("2026-06-04T18:30:00+08:00"))
        );

        assertTrue(repository.atomicCreateCalled);
        assertEquals(response.recordId(), repository.findByIdempotencyScope("user-id:record-create-atomic").orElseThrow().recordId);
    }

    private static final class SnapshotRecordRepository implements RecordRepository {
        private final Map<String, StoredRecord> recordsById = new HashMap<>();

        @Override
        public Optional<StoredRecord> findById(String recordId) {
            return Optional.ofNullable(recordsById.get(recordId)).map(SnapshotRecordRepository::copyOf);
        }

        @Override
        public Optional<StoredRecord> findByIdempotencyScope(String idempotencyScope) {
            return Optional.empty();
        }

        @Override
        public Collection<StoredRecord> findAll() {
            return recordsById.values().stream()
                    .map(SnapshotRecordRepository::copyOf)
                    .toList();
        }

        @Override
        public void save(StoredRecord record) {
            recordsById.put(record.recordId, copyOf(record));
        }

        @Override
        public void saveIdempotencyMapping(String idempotencyScope, String recordId) {
        }

        private StoredRecord storedRecord(String recordId) {
            return recordsById.get(recordId);
        }

        private static StoredRecord copyOf(StoredRecord record) {
            return new StoredRecord(
                    record.recordId,
                    record.userId,
                    record.type,
                    record.status,
                    record.textContent,
                    List.copyOf(record.fileIds),
                    record.locationId,
                    record.occurredAt,
                    record.createdAt,
                    record.updatedAt,
                    record.deletedAt
            );
        }
    }

    private static final class AtomicCreateRecordRepository implements RecordRepository {
        private final Map<String, StoredRecord> recordsById = new HashMap<>();
        private final Map<String, String> recordIdsByIdempotencyScope = new HashMap<>();
        private boolean atomicCreateCalled;

        @Override
        public Optional<StoredRecord> findById(String recordId) {
            return Optional.ofNullable(recordsById.get(recordId));
        }

        @Override
        public Optional<StoredRecord> findByIdempotencyScope(String idempotencyScope) {
            String recordId = recordIdsByIdempotencyScope.get(idempotencyScope);
            return recordId == null ? Optional.empty() : findById(recordId);
        }

        @Override
        public Collection<StoredRecord> findAll() {
            return recordsById.values();
        }

        @Override
        public void save(StoredRecord record) {
            throw new AssertionError("创建记录必须通过原子保存入口写入记录和幂等映射");
        }

        @Override
        public void saveCreatedRecord(StoredRecord record, String idempotencyScope) {
            atomicCreateCalled = true;
            recordsById.put(record.recordId, record);
            recordIdsByIdempotencyScope.put(idempotencyScope, record.recordId);
        }

        @Override
        public void saveIdempotencyMapping(String idempotencyScope, String recordId) {
            throw new AssertionError("创建记录必须通过原子保存入口写入记录和幂等映射");
        }
    }
}
