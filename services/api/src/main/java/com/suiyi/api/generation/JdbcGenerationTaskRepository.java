package com.suiyi.api.generation;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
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
class JdbcGenerationTaskRepository implements GenerationTaskRepository {

    private static final String GENERATION_TASK_RESOURCE_TYPE = "generation_task";
    private static final int[] TWO_UUID_TYPES = new int[]{Types.OTHER, Types.OTHER};

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    JdbcGenerationTaskRepository(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<StoredGenerationTask> findById(String taskId) {
        Optional<UUID> taskUuid = parseUuid(taskId);
        if (taskUuid.isEmpty()) {
            return Optional.empty();
        }

        List<StoredGenerationTask> tasks = jdbcTemplate.query(
                JdbcGenerationTaskSql.FIND_TASK_BY_ID,
                new Object[]{taskUuid.get()},
                new int[]{Types.OTHER},
                this::mapTask
        );
        return tasks.stream().findFirst();
    }

    @Override
    public Optional<StoredGenerationTask> findByIdForUser(String taskId, String userId) {
        Optional<UUID> taskUuid = parseUuid(taskId);
        Optional<UUID> userUuid = parseUuid(userId);
        if (taskUuid.isEmpty() || userUuid.isEmpty()) {
            return Optional.empty();
        }

        List<StoredGenerationTask> tasks = jdbcTemplate.query(
                JdbcGenerationTaskSql.FIND_TASK_BY_ID_FOR_USER,
                new Object[]{taskUuid.get(), userUuid.get()},
                TWO_UUID_TYPES,
                this::mapTask
        );
        return tasks.stream().findFirst();
    }

    @Override
    public Optional<StoredGenerationTask> findByIdempotencyScope(String idempotencyScope) {
        List<StoredGenerationTask> tasks = jdbcTemplate.query(
                JdbcGenerationTaskSql.FIND_TASK_BY_IDEMPOTENCY_SCOPE,
                new Object[]{idempotencyScope},
                new int[]{Types.VARCHAR},
                this::mapTask
        );
        return tasks.stream().findFirst();
    }

    @Override
    public Collection<StoredGenerationTask> findAll() {
        return jdbcTemplate.query(
                JdbcGenerationTaskSql.FIND_ALL_TASKS,
                this::mapTask
        );
    }

    @Override
    public void save(StoredGenerationTask task) {
        transactionTemplate.executeWithoutResult(status -> jdbcTemplate.update(
                JdbcGenerationTaskSql.UPSERT_TASK,
                upsertTaskArgs(task),
                JdbcGenerationTaskSql.UPSERT_TASK_TYPES
        ));
    }

    @Override
    public StoredGenerationTask saveCreatedTask(StoredGenerationTask task, String idempotencyScope) {
        transactionTemplate.executeWithoutResult(status -> {
            int inserted = jdbcTemplate.update(
                    JdbcGenerationTaskSql.INSERT_CREATED_TASK,
                    taskArgs(task),
                    JdbcGenerationTaskSql.INSERT_CREATED_TASK_TYPES
            );
            if (inserted > 0) {
                saveIdempotencyMappingInCurrentTransaction(idempotencyScope, task.taskId);
            }
        });
        return findByIdempotencyScope(idempotencyScope)
                .or(() -> findByUserIdempotencyKey(task.userId, task.idempotencyKey))
                .orElse(task);
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String taskId) {
        saveIdempotencyMappingInCurrentTransaction(idempotencyScope, taskId);
    }

    private Optional<StoredGenerationTask> findByUserIdempotencyKey(String userId, String idempotencyKey) {
        Optional<UUID> userUuid = parseUuid(userId);
        if (userUuid.isEmpty()) {
            return Optional.empty();
        }
        List<StoredGenerationTask> tasks = jdbcTemplate.query(
                JdbcGenerationTaskSql.FIND_TASK_BY_USER_IDEMPOTENCY_KEY,
                new Object[]{userUuid.get(), idempotencyKey},
                new int[]{Types.OTHER, Types.VARCHAR},
                this::mapTask
        );
        return tasks.stream().findFirst();
    }

    private void saveIdempotencyMappingInCurrentTransaction(String idempotencyScope, String taskId) {
        parseUuid(taskId).ifPresent(taskUuid -> jdbcTemplate.update(
                JdbcGenerationTaskSql.SAVE_IDEMPOTENCY_MAPPING,
                new Object[]{idempotencyScope, GENERATION_TASK_RESOURCE_TYPE, taskUuid},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER}
        ));
    }

    private Object[] taskArgs(StoredGenerationTask task) {
        return new Object[]{
                uuid(task.taskId),
                uuid(task.userId),
                task.taskType,
                task.style,
                task.status,
                task.startDate,
                task.endDate,
                uuidArray(task.recordIds),
                uuidArray(task.fileIds),
                uuidArray(task.locationIds),
                task.quotaCharged,
                task.idempotencyKey,
                task.progress,
                task.queuedAt
        };
    }

    private Object[] upsertTaskArgs(StoredGenerationTask task) {
        return new Object[]{
                uuid(task.taskId),
                uuid(task.userId),
                task.taskType,
                task.style,
                task.status,
                task.startDate,
                task.endDate,
                uuidArray(task.recordIds),
                uuidArray(task.fileIds),
                uuidArray(task.locationIds),
                task.quotaCharged,
                task.idempotencyKey,
                task.progress,
                task.queuedAt,
                uuidOrNull(task.resultMemoryId),
                task.errorCode,
                task.errorMessage
        };
    }

    private StoredGenerationTask mapTask(ResultSet rs, int rowNum) throws SQLException {
        return new StoredGenerationTask(
                uuidString(rs, "id"),
                uuidString(rs, "user_id"),
                rs.getString("task_type"),
                rs.getString("style"),
                rs.getString("status"),
                rs.getObject("start_date", LocalDate.class),
                rs.getObject("end_date", LocalDate.class),
                uuidArrayStrings(rs, "input_record_ids"),
                uuidArrayStrings(rs, "input_file_ids"),
                uuidArrayStrings(rs, "input_location_ids"),
                rs.getInt("progress"),
                rs.getBoolean("quota_charged"),
                rs.getString("idempotency_key"),
                rs.getObject("queued_at", OffsetDateTime.class),
                rs.getString("error_code"),
                rs.getString("error_message"),
                nullableUuidString(rs, "result_memory_id")
        );
    }

    private List<String> uuidArrayStrings(ResultSet rs, String columnName) throws SQLException {
        Array sqlArray = rs.getArray(columnName);
        if (sqlArray == null) {
            return List.of();
        }
        Object values = sqlArray.getArray();
        if (values instanceof UUID[] uuids) {
            return Arrays.stream(uuids).map(UUID::toString).toList();
        }
        if (values instanceof Object[] objects) {
            return Arrays.stream(objects).map(Object::toString).toList();
        }
        return List.of();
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

    private UUID[] uuidArray(List<String> values) {
        return values.stream()
                .map(UUID::fromString)
                .toArray(UUID[]::new);
    }

    private Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
