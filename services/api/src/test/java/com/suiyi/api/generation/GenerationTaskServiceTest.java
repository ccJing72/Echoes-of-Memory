package com.suiyi.api.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.auth.AuthenticatedUser;
import com.suiyi.api.common.exception.BusinessException;
import com.suiyi.api.files.FileService;
import com.suiyi.api.locations.LocationService;
import com.suiyi.api.records.RecordService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GenerationTaskServiceTest {

    @BeforeEach
    void setUp() {
        AuthContext.clear();
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void shouldRejectCreateGenerationTaskWithoutAuthContext() {
        FileService fileService = new FileService();
        LocationService locationService = new LocationService();
        RecordService recordService = new RecordService(fileService, locationService);
        GenerationTaskService generationTaskService = new GenerationTaskService(
                recordService,
                fileService,
                locationService,
                new InMemoryGenerationTaskRepository()
        );

        BusinessException exception = assertThrows(BusinessException.class, () -> generationTaskService.createGenerationTask(
                "Bearer access_test-token",
                "generation-create-without-auth-context",
                new CreateGenerationTaskRequest(
                        "memory_image_text",
                        LocalDate.parse("2026-06-01"),
                        LocalDate.parse("2026-06-04"),
                        "warm",
                        List.of("record"),
                        List.of("record-id"),
                        List.of(),
                        List.of(),
                        true
                )
        ));

        assertEquals("common.unauthorized", exception.code());
    }

    @Test
    void shouldCreateGenerationTaskThroughRepositoryAtomicEntry() {
        RecordService recordService = mock(RecordService.class);
        FileService fileService = mock(FileService.class);
        LocationService locationService = mock(LocationService.class);
        TrackingGenerationTaskRepository generationTaskRepository = new TrackingGenerationTaskRepository();
        GenerationTaskService generationTaskService = new GenerationTaskService(
                recordService,
                fileService,
                locationService,
                generationTaskRepository
        );
        AuthContext.setCurrentUser(new AuthenticatedUser(USER_ID, "access_test-token"));
        CreateGenerationTaskRequest request = generationTaskRequest();

        CreateGenerationTaskResponse response = generationTaskService.createGenerationTask(
                "Bearer access_test-token",
                "generation-create-repository",
                request
        );

        assertEquals(generationTaskRepository.savedTask.taskId, response.taskId());
        assertEquals("queued", response.status());
        assertEquals(USER_ID + ":generation_task:generation-create-repository", generationTaskRepository.savedIdempotencyScope);
        assertEquals(USER_ID, generationTaskRepository.savedTask.userId);
        assertEquals("memory_text_image", generationTaskRepository.savedTask.taskType);
        assertEquals("healing", generationTaskRepository.savedTask.style);
        assertEquals(List.of(RECORD_ID), generationTaskRepository.savedTask.recordIds);
        assertEquals(List.of(FILE_ID), generationTaskRepository.savedTask.fileIds);
        assertEquals(List.of(LOCATION_ID), generationTaskRepository.savedTask.locationIds);
        verify(recordService).validateActiveRecordsForCurrentUser(List.of(RECORD_ID));
        verify(fileService).validateAvailableFilesForCurrentUser(List.of(FILE_ID));
        verify(locationService).validateActiveLocationsForCurrentUser(List.of(LOCATION_ID));
    }

    @Test
    void shouldQueryGenerationTaskThroughUserScopedRepositoryMethod() {
        RecordService recordService = mock(RecordService.class);
        FileService fileService = mock(FileService.class);
        LocationService locationService = mock(LocationService.class);
        TrackingGenerationTaskRepository generationTaskRepository = new TrackingGenerationTaskRepository();
        generationTaskRepository.taskToFind = storedTask("task-for-current-user", USER_ID);
        GenerationTaskService generationTaskService = new GenerationTaskService(
                recordService,
                fileService,
                locationService,
                generationTaskRepository
        );
        AuthContext.setCurrentUser(new AuthenticatedUser(USER_ID, "access_test-token"));

        GenerationTaskStatusResponse response = generationTaskService.getGenerationTaskStatus(
                "Bearer access_test-token",
                "task-for-current-user"
        );

        assertEquals("task-for-current-user", generationTaskRepository.queriedTaskId);
        assertEquals(USER_ID, generationTaskRepository.queriedUserId);
        assertEquals("task-for-current-user", response.taskId());
        assertEquals("queued", response.status());
    }

    private static final String USER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String RECORD_ID = "22222222-2222-2222-2222-222222222222";
    private static final String FILE_ID = "33333333-3333-3333-3333-333333333333";
    private static final String LOCATION_ID = "44444444-4444-4444-4444-444444444444";

    private static CreateGenerationTaskRequest generationTaskRequest() {
        return new CreateGenerationTaskRequest(
                "memory_text_image",
                LocalDate.parse("2026-06-01"),
                LocalDate.parse("2026-06-04"),
                "healing",
                List.of("text", "photo", "location"),
                List.of(RECORD_ID),
                List.of(FILE_ID),
                List.of(LOCATION_ID),
                true
        );
    }

    private static StoredGenerationTask storedTask(String taskId, String userId) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        return new StoredGenerationTask(
                taskId,
                userId,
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
                "generation-create-repository",
                now,
                null,
                null,
                null
        );
    }

    private static final class TrackingGenerationTaskRepository implements GenerationTaskRepository {
        private StoredGenerationTask savedTask;
        private String savedIdempotencyScope;
        private StoredGenerationTask taskToFind;
        private String queriedTaskId;
        private String queriedUserId;

        @Override
        public Optional<StoredGenerationTask> findById(String taskId) {
            return Optional.empty();
        }

        @Override
        public Optional<StoredGenerationTask> findByIdForUser(String taskId, String userId) {
            queriedTaskId = taskId;
            queriedUserId = userId;
            return Optional.ofNullable(taskToFind);
        }

        @Override
        public Optional<StoredGenerationTask> findByIdempotencyScope(String idempotencyScope) {
            return Optional.empty();
        }

        @Override
        public Collection<StoredGenerationTask> findAll() {
            return List.of();
        }

        @Override
        public void save(StoredGenerationTask task) {
        }

        @Override
        public void saveIdempotencyMapping(String idempotencyScope, String taskId) {
        }

        @Override
        public StoredGenerationTask saveCreatedTask(StoredGenerationTask task, String idempotencyScope) {
            savedTask = task;
            savedIdempotencyScope = idempotencyScope;
            return task;
        }
    }
}
