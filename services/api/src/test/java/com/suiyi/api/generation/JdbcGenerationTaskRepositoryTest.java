package com.suiyi.api.generation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

class JdbcGenerationTaskRepositoryTest {

    private static final String TASK_ID = "11111111-1111-1111-1111-111111111111";
    private static final String USER_ID = "22222222-2222-2222-2222-222222222222";
    private static final String RECORD_ID = "33333333-3333-3333-3333-333333333333";
    private static final String FILE_ID = "44444444-4444-4444-4444-444444444444";
    private static final String LOCATION_ID = "55555555-5555-5555-5555-555555555555";

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final SimpleTransactionStatus transactionStatus = new SimpleTransactionStatus();
    private final JdbcGenerationTaskRepository repository = new JdbcGenerationTaskRepository(jdbcTemplate, transactionManager);

    @Test
    void saveCreatedTaskShouldPersistTaskAndIdempotencyMappingInOneTransaction() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredGenerationTask task = storedTask();
        when(jdbcTemplate.update(
                eq(JdbcGenerationTaskSql.INSERT_CREATED_TASK),
                any(Object[].class),
                aryEq(JdbcGenerationTaskSql.INSERT_CREATED_TASK_TYPES)
        )).thenReturn(1);
        ArgumentCaptor<Object[]> taskArgs = ArgumentCaptor.forClass(Object[].class);

        StoredGenerationTask savedTask = repository.saveCreatedTask(task, USER_ID + ":generation-create-1");

        InOrder inOrder = inOrder(transactionManager, jdbcTemplate);
        inOrder.verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcGenerationTaskSql.INSERT_CREATED_TASK),
                taskArgs.capture(),
                aryEq(JdbcGenerationTaskSql.INSERT_CREATED_TASK_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcGenerationTaskSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":generation-create-1", "generation_task", uuid(TASK_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
        inOrder.verify(transactionManager).commit(transactionStatus);
        assertEquals(TASK_ID, savedTask.taskId);
        assertCreatedTaskArgs(taskArgs.getValue());
    }

    @Test
    void findByIdForUserShouldUseUserScopedSql() {
        StoredGenerationTask row = storedTask();
        when(jdbcTemplate.query(
                eq(JdbcGenerationTaskSql.FIND_TASK_BY_ID_FOR_USER),
                aryEq(new Object[]{uuid(TASK_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(row));

        Optional<StoredGenerationTask> task = repository.findByIdForUser(TASK_ID, USER_ID);

        assertEquals(TASK_ID, task.orElseThrow().taskId);
    }

    @Test
    void findByIdempotencyScopeShouldJoinCommonIdempotencyTable() {
        StoredGenerationTask row = storedTask();
        when(jdbcTemplate.query(
                eq(JdbcGenerationTaskSql.FIND_TASK_BY_IDEMPOTENCY_SCOPE),
                aryEq(new Object[]{USER_ID + ":generation_task:generation-create-1"}),
                aryEq(new int[]{Types.VARCHAR}),
                anyRowMapper()
        )).thenReturn(List.of(row));

        Optional<StoredGenerationTask> task = repository.findByIdempotencyScope(USER_ID + ":generation_task:generation-create-1");

        assertEquals(TASK_ID, task.orElseThrow().taskId);
    }

    @Test
    void saveShouldPersistTaskStatusResultAndErrorFields() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredGenerationTask task = storedTask();
        task.status = "failed";
        task.progress = 80;
        task.resultMemoryId = "66666666-6666-6666-6666-666666666666";
        task.errorCode = "generation.task_timeout";
        task.errorMessage = "worker timeout";
        ArgumentCaptor<Object[]> taskArgs = ArgumentCaptor.forClass(Object[].class);

        repository.save(task);

        verify(jdbcTemplate).update(
                eq(JdbcGenerationTaskSql.UPSERT_TASK),
                taskArgs.capture(),
                aryEq(JdbcGenerationTaskSql.UPSERT_TASK_TYPES)
        );
        assertEquals("failed", taskArgs.getValue()[4]);
        assertEquals(80, taskArgs.getValue()[12]);
        assertEquals(uuid("66666666-6666-6666-6666-666666666666"), taskArgs.getValue()[14]);
        assertEquals("generation.task_timeout", taskArgs.getValue()[15]);
        assertEquals("worker timeout", taskArgs.getValue()[16]);
    }

    @Test
    void inMemoryRepositoryShouldCreateOnlyOneTaskForSameIdempotencyScope() {
        GenerationTaskRepository repository = new InMemoryGenerationTaskRepository();
        StoredGenerationTask firstTask = storedTask("66666666-6666-6666-6666-666666666666");
        StoredGenerationTask secondTask = storedTask("77777777-7777-7777-7777-777777777777");

        StoredGenerationTask firstSaved = repository.saveCreatedTask(firstTask, USER_ID + ":generation_task:generation-create-1");
        StoredGenerationTask secondSaved = repository.saveCreatedTask(secondTask, USER_ID + ":generation_task:generation-create-1");

        assertEquals(firstSaved.taskId, secondSaved.taskId);
        assertEquals(1, repository.findAll().size());
    }

    private static StoredGenerationTask storedTask() {
        return storedTask(TASK_ID);
    }

    private static StoredGenerationTask storedTask(String taskId) {
        return new StoredGenerationTask(
                taskId,
                USER_ID,
                "memory_text_image",
                "healing",
                "queued",
                LocalDate.parse("2026-06-01"),
                LocalDate.parse("2026-06-04"),
                List.of(RECORD_ID),
                List.of(FILE_ID),
                List.of(LOCATION_ID),
                0,
                true,
                "generation-create-1",
                OffsetDateTime.parse("2026-06-04T18:30:00+08:00"),
                null,
                null,
                null
        );
    }

    private static void assertCreatedTaskArgs(Object[] args) {
        assertEquals(uuid(TASK_ID), args[0]);
        assertEquals(uuid(USER_ID), args[1]);
        assertEquals("memory_text_image", args[2]);
        assertEquals("healing", args[3]);
        assertEquals("queued", args[4]);
        assertEquals(LocalDate.parse("2026-06-01"), args[5]);
        assertEquals(LocalDate.parse("2026-06-04"), args[6]);
        assertArrayEquals(new UUID[]{uuid(RECORD_ID)}, (UUID[]) args[7]);
        assertArrayEquals(new UUID[]{uuid(FILE_ID)}, (UUID[]) args[8]);
        assertArrayEquals(new UUID[]{uuid(LOCATION_ID)}, (UUID[]) args[9]);
        assertEquals(true, args[10]);
        assertEquals("generation-create-1", args[11]);
        assertEquals(0, args[12]);
        assertEquals(OffsetDateTime.parse("2026-06-04T18:30:00+08:00"), args[13]);
    }

    private static UUID uuid(String value) {
        return UUID.fromString(value);
    }

    @SuppressWarnings("unchecked")
    private static <T> RowMapper<T> anyRowMapper() {
        return any(RowMapper.class);
    }
}
