package com.suiyi.api.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

class JdbcRecordRepositoryTest {

    private static final String RECORD_ID = "11111111-1111-1111-1111-111111111111";
    private static final String USER_ID = "22222222-2222-2222-2222-222222222222";
    private static final String FILE_ID = "33333333-3333-3333-3333-333333333333";
    private static final String SECOND_FILE_ID = "44444444-4444-4444-4444-444444444444";
    private static final String LOCATION_ID = "55555555-5555-5555-5555-555555555555";

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final SimpleTransactionStatus transactionStatus = new SimpleTransactionStatus();
    private final JdbcRecordRepository repository = new JdbcRecordRepository(jdbcTemplate, transactionManager);

    @Test
    void saveShouldUpsertRecordAndRebuildRecordFilesInOneTransaction() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredRecord record = storedRecord(List.of(FILE_ID, SECOND_FILE_ID), null);

        repository.save(record);

        InOrder inOrder = inOrder(transactionManager, jdbcTemplate);
        inOrder.verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.UPSERT_RECORD),
                aryEq(upsertArgs(record)),
                aryEq(JdbcRecordSql.UPSERT_RECORD_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.DELETE_RECORD_FILES_FOR_RECORD),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER})
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.INSERT_RECORD_FILE),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(FILE_ID), uuid(USER_ID), "original", 0}),
                aryEq(JdbcRecordSql.INSERT_RECORD_FILE_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.INSERT_RECORD_FILE),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(SECOND_FILE_ID), uuid(USER_ID), "original", 1}),
                aryEq(JdbcRecordSql.INSERT_RECORD_FILE_TYPES)
        );
        inOrder.verify(transactionManager).commit(transactionStatus);
    }

    @Test
    void saveShouldRollbackWhenRecordFileRebuildFails() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredRecord record = storedRecord(List.of(FILE_ID), null);
        DataIntegrityViolationException failure = new DataIntegrityViolationException("record file ownership mismatch");
        when(jdbcTemplate.update(
                eq(JdbcRecordSql.INSERT_RECORD_FILE),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(FILE_ID), uuid(USER_ID), "original", 0}),
                aryEq(JdbcRecordSql.INSERT_RECORD_FILE_TYPES)
        )).thenThrow(failure);

        DataIntegrityViolationException thrown = assertThrows(DataIntegrityViolationException.class, () -> repository.save(record));

        assertEquals(failure, thrown);
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void saveCreatedRecordShouldPersistRecordFilesAndIdempotencyMappingInOneTransaction() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredRecord record = storedRecord(List.of(FILE_ID), null);

        repository.saveCreatedRecord(record, USER_ID + ":record-create-1");

        InOrder inOrder = inOrder(transactionManager, jdbcTemplate);
        inOrder.verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.UPSERT_RECORD),
                aryEq(upsertArgs(record)),
                aryEq(JdbcRecordSql.UPSERT_RECORD_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.DELETE_RECORD_FILES_FOR_RECORD),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER})
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.INSERT_RECORD_FILE),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(FILE_ID), uuid(USER_ID), "original", 0}),
                aryEq(JdbcRecordSql.INSERT_RECORD_FILE_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcRecordSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":record-create-1", "record", uuid(RECORD_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
        inOrder.verify(transactionManager).commit(transactionStatus);
    }

    @Test
    void saveIdempotencyMappingShouldPersistRecordScope() {
        repository.saveIdempotencyMapping(USER_ID + ":record-create-1", RECORD_ID);

        verify(jdbcTemplate).update(
                eq(JdbcRecordSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":record-create-1", "record", uuid(RECORD_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
    }

    @Test
    void findActiveByIdForUserShouldUseUserScopedSqlAndLoadFileBindings() {
        StoredRecord row = storedRecord(List.of(), null);
        when(jdbcTemplate.query(
                eq(JdbcRecordSql.FIND_ACTIVE_RECORD_BY_ID),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(row));
        when(jdbcTemplate.query(
                eq(JdbcRecordSql.LIST_RECORD_FILE_IDS),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(FILE_ID));

        Optional<StoredRecord> record = repository.findActiveByIdForUser(RECORD_ID, USER_ID);

        assertEquals(List.of(FILE_ID), record.orElseThrow().fileIds);
    }

    @Test
    void findActiveRecordsForUserShouldUseUserScopedKeysetSql() {
        OffsetDateTime startAt = OffsetDateTime.parse("2026-06-01T00:00:00+08:00");
        OffsetDateTime endAt = OffsetDateTime.parse("2026-06-30T23:59:59+08:00");
        OffsetDateTime cursorOccurredAt = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        StoredRecord row = storedRecord(List.of(), null);
        Object[] expectedArgs = new Object[]{
                uuid(USER_ID),
                "text",
                "text",
                startAt,
                endAt,
                cursorOccurredAt,
                cursorOccurredAt,
                cursorOccurredAt,
                uuid(RECORD_ID),
                51
        };
        int[] expectedTypes = new int[]{
                Types.OTHER,
                Types.VARCHAR,
                Types.VARCHAR,
                Types.TIMESTAMP_WITH_TIMEZONE,
                Types.TIMESTAMP_WITH_TIMEZONE,
                Types.TIMESTAMP_WITH_TIMEZONE,
                Types.TIMESTAMP_WITH_TIMEZONE,
                Types.TIMESTAMP_WITH_TIMEZONE,
                Types.OTHER,
                Types.INTEGER
        };
        when(jdbcTemplate.query(
                eq(JdbcRecordSql.LIST_ACTIVE_RECORDS),
                aryEq(expectedArgs),
                aryEq(expectedTypes),
                anyRowMapper()
        )).thenReturn(List.of(row));
        when(jdbcTemplate.query(
                eq(JdbcRecordSql.LIST_RECORD_FILE_IDS),
                aryEq(new Object[]{uuid(RECORD_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(FILE_ID));

        List<StoredRecord> records = repository.findActiveRecordsForUser(
                USER_ID,
                "text",
                startAt,
                endAt,
                cursorOccurredAt,
                RECORD_ID,
                51
        );

        assertEquals(List.of(FILE_ID), records.get(0).fileIds);
    }

    private static StoredRecord storedRecord(List<String> fileIds, OffsetDateTime deletedAt) {
        OffsetDateTime occurredAt = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        OffsetDateTime updatedAt = OffsetDateTime.parse("2026-06-04T18:31:00+08:00");
        return new StoredRecord(
                RECORD_ID,
                USER_ID,
                "text",
                deletedAt == null ? "active" : "deleted",
                "今天傍晚的风很舒服。",
                fileIds,
                LOCATION_ID,
                occurredAt,
                occurredAt,
                updatedAt,
                deletedAt
        );
    }

    private static Object[] upsertArgs(StoredRecord record) {
        return new Object[]{
                uuid(record.recordId),
                uuid(record.userId),
                record.type,
                record.status,
                record.textContent,
                uuid(record.locationId),
                record.occurredAt,
                record.createdAt,
                record.updatedAt,
                record.deletedAt
        };
    }

    private static UUID uuid(String value) {
        return UUID.fromString(value);
    }

    @SuppressWarnings("unchecked")
    private static <T> RowMapper<T> anyRowMapper() {
        return any(RowMapper.class);
    }
}
