package com.suiyi.api.files;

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
class JdbcFileRepository implements FileRepository {

    private static final String FILE_RESOURCE_TYPE = "file";
    private static final int[] TWO_UUID_TYPES = new int[]{Types.OTHER, Types.OTHER};

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    JdbcFileRepository(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<StoredFile> findById(String fileId) {
        UUID fileUuid = parseUuid(fileId).orElse(null);
        if (fileUuid == null) {
            return Optional.empty();
        }

        List<StoredFile> files = jdbcTemplate.query(
                JdbcFileSql.FIND_FILE_BY_ID,
                new Object[]{fileUuid},
                new int[]{Types.OTHER},
                this::mapFile
        );
        return files.stream().findFirst();
    }

    @Override
    public Optional<StoredFile> findPendingByIdForUser(String fileId, String userId) {
        Optional<UUID> fileUuid = parseUuid(fileId);
        Optional<UUID> userUuid = parseUuid(userId);
        if (fileUuid.isEmpty() || userUuid.isEmpty()) {
            return Optional.empty();
        }

        List<StoredFile> files = jdbcTemplate.query(
                JdbcFileSql.FIND_PENDING_FILE_BY_ID,
                new Object[]{fileUuid.get(), userUuid.get()},
                TWO_UUID_TYPES,
                this::mapFile
        );
        return files.stream().findFirst();
    }

    @Override
    public Optional<StoredFile> findAvailableByIdForUser(String fileId, String userId) {
        Optional<UUID> fileUuid = parseUuid(fileId);
        Optional<UUID> userUuid = parseUuid(userId);
        if (fileUuid.isEmpty() || userUuid.isEmpty()) {
            return Optional.empty();
        }

        List<StoredFile> files = jdbcTemplate.query(
                JdbcFileSql.FIND_AVAILABLE_FILE_BY_ID,
                new Object[]{fileUuid.get(), userUuid.get()},
                TWO_UUID_TYPES,
                this::mapFile
        );
        return files.stream().findFirst();
    }

    @Override
    public Optional<StoredFile> findByIdempotencyScope(String idempotencyScope) {
        List<StoredFile> files = jdbcTemplate.query(
                JdbcFileSql.FIND_FILE_BY_IDEMPOTENCY_SCOPE,
                new Object[]{idempotencyScope},
                new int[]{Types.VARCHAR},
                this::mapFile
        );
        return files.stream().findFirst();
    }

    @Override
    public Collection<StoredFile> findAll() {
        return jdbcTemplate.query(
                JdbcFileSql.FIND_ALL_FILES,
                this::mapFile
        );
    }

    @Override
    public void save(StoredFile file) {
        transactionTemplate.executeWithoutResult(status -> saveFile(file));
    }

    @Override
    public void saveCreatedFile(StoredFile file, String idempotencyScope) {
        transactionTemplate.executeWithoutResult(status -> {
            saveFile(file);
            saveIdempotencyMappingInCurrentTransaction(idempotencyScope, file.fileId);
        });
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String fileId) {
        saveIdempotencyMappingInCurrentTransaction(idempotencyScope, fileId);
    }

    private void saveFile(StoredFile file) {
        jdbcTemplate.update(
                JdbcFileSql.UPSERT_FILE,
                upsertArgs(file),
                JdbcFileSql.UPSERT_FILE_TYPES
        );
    }

    private Object[] upsertArgs(StoredFile file) {
        return new Object[]{
                uuid(file.fileId),
                uuid(file.userId),
                file.bucket,
                file.objectKey,
                file.fileType,
                file.mimeType,
                file.sizeBytes,
                file.width,
                file.height,
                integerOrNull(file.durationMs),
                file.takenAt,
                uuidOrNull(file.thumbnailFileId),
                file.storageStatus,
                file.checksum,
                file.uploadExpiresAt == null ? null : file.uploadExpiresAt.toString(),
                file.createdAt,
                file.updatedAt,
                file.deletedAt
        };
    }

    private void saveIdempotencyMappingInCurrentTransaction(String idempotencyScope, String fileId) {
        parseUuid(fileId).ifPresent(fileUuid -> jdbcTemplate.update(
                JdbcFileSql.SAVE_IDEMPOTENCY_MAPPING,
                new Object[]{idempotencyScope, FILE_RESOURCE_TYPE, fileUuid},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER}
        ));
    }

    private StoredFile mapFile(ResultSet rs, int rowNum) throws SQLException {
        return new StoredFile(
                uuidString(rs, "id"),
                uuidString(rs, "user_id"),
                rs.getString("bucket"),
                rs.getString("object_key"),
                rs.getString("file_type"),
                rs.getString("mime_type"),
                rs.getLong("size_bytes"),
                nullableInteger(rs, "width"),
                nullableInteger(rs, "height"),
                nullableLong(rs, "duration_ms"),
                rs.getObject("taken_at", OffsetDateTime.class),
                nullableUuidString(rs, "thumbnail_file_id"),
                rs.getString("storage_status"),
                rs.getString("checksum"),
                nullableOffsetDateTime(rs.getString("upload_expires_at")),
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

    private Integer nullableInteger(ResultSet rs, String columnName) throws SQLException {
        return rs.getObject(columnName, Integer.class);
    }

    private Long nullableLong(ResultSet rs, String columnName) throws SQLException {
        Integer value = rs.getObject(columnName, Integer.class);
        return value == null ? null : value.longValue();
    }

    private OffsetDateTime nullableOffsetDateTime(String value) {
        return value == null ? null : OffsetDateTime.parse(value);
    }

    private Integer integerOrNull(Long value) {
        return value == null ? null : value.intValue();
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
