package com.suiyi.api.records;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("db")
class JdbcRecordRepository implements RecordRepository {

    private static final String RECORD_RESOURCE_TYPE = "record";
    private static final int[] TWO_UUID_TYPES = new int[]{Types.OTHER, Types.OTHER};

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    JdbcRecordRepository(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<StoredRecord> findById(String recordId) {
        UUID recordUuid = parseUuid(recordId).orElse(null);
        if (recordUuid == null) {
            return Optional.empty();
        }

        List<StoredRecord> records = jdbcTemplate.query(
                JdbcRecordSql.FIND_RECORD_BY_ID,
                new Object[]{recordUuid},
                new int[]{Types.OTHER},
                this::mapRecord
        );
        return records.stream().findFirst().map(this::withFileIds);
    }

    @Override
    public Optional<StoredRecord> findActiveByIdForUser(String recordId, String userId) {
        Optional<UUID> recordUuid = parseUuid(recordId);
        Optional<UUID> userUuid = parseUuid(userId);
        if (recordUuid.isEmpty() || userUuid.isEmpty()) {
            return Optional.empty();
        }

        List<StoredRecord> records = jdbcTemplate.query(
                JdbcRecordSql.FIND_ACTIVE_RECORD_BY_ID,
                new Object[]{recordUuid.get(), userUuid.get()},
                TWO_UUID_TYPES,
                this::mapRecord
        );
        return records.stream().findFirst().map(this::withFileIds);
    }

    @Override
    public Optional<StoredRecord> findByIdempotencyScope(String idempotencyScope) {
        List<StoredRecord> records = jdbcTemplate.query(
                JdbcRecordSql.FIND_RECORD_BY_IDEMPOTENCY_SCOPE,
                new Object[]{idempotencyScope},
                new int[]{Types.VARCHAR},
                this::mapRecord
        );
        return records.stream().findFirst().map(this::withFileIds);
    }

    @Override
    public Collection<StoredRecord> findAll() {
        return jdbcTemplate.query(
                        JdbcRecordSql.FIND_ALL_RECORDS,
                        this::mapRecord
                ).stream()
                .map(this::withFileIds)
                .toList();
    }

    @Override
    public List<StoredRecord> findActiveRecordsForUser(
            String userId,
            String type,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            OffsetDateTime cursorOccurredAt,
            String cursorRecordId,
            int limit
    ) {
        UUID cursorRecordUuid = cursorRecordId == null ? null : uuid(cursorRecordId);
        return jdbcTemplate.query(
                        JdbcRecordSql.LIST_ACTIVE_RECORDS,
                        new Object[]{
                                uuid(userId),
                                type,
                                type,
                                startAt,
                                endAt,
                                cursorOccurredAt,
                                cursorOccurredAt,
                                cursorOccurredAt,
                                cursorRecordUuid,
                                limit
                        },
                        JdbcRecordSql.LIST_ACTIVE_RECORDS_TYPES,
                        this::mapRecord
                ).stream()
                .map(this::withFileIds)
                .toList();
    }

    @Override
    public void save(StoredRecord record) {
        transactionTemplate.executeWithoutResult(status -> {
            saveRecord(record);
        });
    }

    @Override
    public void saveCreatedRecord(StoredRecord record, String idempotencyScope) {
        transactionTemplate.executeWithoutResult(status -> {
            saveRecord(record);
            saveIdempotencyMappingInCurrentTransaction(idempotencyScope, record.recordId);
        });
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String recordId) {
        saveIdempotencyMappingInCurrentTransaction(idempotencyScope, recordId);
    }

    private void saveRecord(StoredRecord record) {
        jdbcTemplate.update(
                JdbcRecordSql.UPSERT_RECORD,
                upsertArgs(record),
                JdbcRecordSql.UPSERT_RECORD_TYPES
        );
        jdbcTemplate.update(
                JdbcRecordSql.DELETE_RECORD_FILES_FOR_RECORD,
                new Object[]{uuid(record.recordId), uuid(record.userId)},
                TWO_UUID_TYPES
        );
        for (int index = 0; index < record.fileIds.size(); index++) {
            jdbcTemplate.update(
                    JdbcRecordSql.INSERT_RECORD_FILE,
                    new Object[]{
                            uuid(record.recordId),
                            uuid(record.fileIds.get(index)),
                            uuid(record.userId),
                            "original",
                            index
                    },
                    JdbcRecordSql.INSERT_RECORD_FILE_TYPES
            );
        }
    }

    private void saveIdempotencyMappingInCurrentTransaction(String idempotencyScope, String recordId) {
        parseUuid(recordId).ifPresent(recordUuid -> jdbcTemplate.update(
                JdbcRecordSql.SAVE_IDEMPOTENCY_MAPPING,
                new Object[]{idempotencyScope, RECORD_RESOURCE_TYPE, recordUuid},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER}
        ));
    }

    private StoredRecord withFileIds(StoredRecord record) {
        List<String> fileIds = jdbcTemplate.query(
                JdbcRecordSql.LIST_RECORD_FILE_IDS,
                new Object[]{uuid(record.recordId), uuid(record.userId)},
                TWO_UUID_TYPES,
                (rs, rowNum) -> uuidString(rs, "file_id")
        );
        return new StoredRecord(
                record.recordId,
                record.userId,
                record.type,
                record.status,
                record.textContent,
                fileIds,
                record.locationId,
                record.occurredAt,
                record.createdAt,
                record.updatedAt,
                record.deletedAt
        );
    }

    private Object[] upsertArgs(StoredRecord record) {
        return new Object[]{
                uuid(record.recordId),
                uuid(record.userId),
                record.type,
                record.status,
                record.textContent,
                uuidOrNull(record.locationId),
                record.occurredAt,
                record.createdAt,
                record.updatedAt,
                record.deletedAt
        };
    }

    private StoredRecord mapRecord(ResultSet rs, int rowNum) throws SQLException {
        return new StoredRecord(
                uuidString(rs, "id"),
                uuidString(rs, "user_id"),
                rs.getString("type"),
                rs.getString("status"),
                rs.getString("text_content"),
                List.of(),
                nullableUuidString(rs, "location_id"),
                rs.getObject("occurred_at", OffsetDateTime.class),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class),
                rs.getObject("deleted_at", OffsetDateTime.class)
        );
    }

    private String uuidString(ResultSet rs, String columnName) throws SQLException {
        return rs.getObject(columnName, UUID.class).toString();
    }

    private String nullableUuidString(ResultSet rs, String columnName) throws SQLException {
        UUID value = rs.getObject(columnName, UUID.class);
        return value == null ? null : value.toString();
    }

    private UUID uuid(String value) {
        return UUID.fromString(value);
    }

    private UUID uuidOrNull(String value) {
        return value == null ? null : uuid(value);
    }

    private Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
