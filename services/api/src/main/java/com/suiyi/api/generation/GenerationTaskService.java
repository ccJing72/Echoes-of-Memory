package com.suiyi.api.generation;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.exception.BusinessException;
import com.suiyi.api.files.FileService;
import com.suiyi.api.locations.LocationService;
import com.suiyi.api.records.RecordService;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class GenerationTaskService {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String GENERATION_TASK_RESOURCE_TYPE = "generation_task";

    private final RecordService recordService;
    private final FileService fileService;
    private final LocationService locationService;
    private final GenerationTaskRepository generationTaskRepository;

    public GenerationTaskService(
            RecordService recordService,
            FileService fileService,
            LocationService locationService
    ) {
        this(recordService, fileService, locationService, new InMemoryGenerationTaskRepository());
    }

    @Autowired
    public GenerationTaskService(
            RecordService recordService,
            FileService fileService,
            LocationService locationService,
            GenerationTaskRepository generationTaskRepository
    ) {
        this.recordService = recordService;
        this.fileService = fileService;
        this.locationService = locationService;
        this.generationTaskRepository = generationTaskRepository;
    }

    public CreateGenerationTaskResponse createGenerationTask(
            String authorization,
            String idempotencyKey,
            CreateGenerationTaskRequest request
    ) {
        if (isEmpty(request.recordIds()) && isEmpty(request.fileIds()) && isEmpty(request.locationIds())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "generation.input_empty", "\u5f53\u524d\u65f6\u95f4\u8303\u56f4\u5185\u6ca1\u6709\u53ef\u7528\u7d20\u6750");
        }
        String userId = currentUserId();
        recordService.validateActiveRecordsForCurrentUser(request.recordIds());
        fileService.validateAvailableFilesForCurrentUser(request.fileIds());
        locationService.validateActiveLocationsForCurrentUser(request.locationIds());

        String idempotencyScope = userId + ":" + GENERATION_TASK_RESOURCE_TYPE + ":" + idempotencyKey;
        StoredGenerationTask existingTask = generationTaskRepository.findByIdempotencyScope(idempotencyScope).orElse(null);
        if (existingTask != null) {
            return toCreateGenerationTaskResponse(existingTask);
        }

        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        StoredGenerationTask task = new StoredGenerationTask(
                UUID.randomUUID().toString(),
                userId,
                request.taskType(),
                request.style(),
                "queued",
                request.startDate(),
                request.endDate(),
                request.recordIds(),
                request.fileIds(),
                request.locationIds(),
                0,
                true,
                idempotencyKey,
                now,
                null,
                null,
                null
        );
        StoredGenerationTask savedTask = generationTaskRepository.saveCreatedTask(task, idempotencyScope);

        return toCreateGenerationTaskResponse(savedTask);
    }

    public GenerationTaskStatusResponse getGenerationTaskStatus(String authorization, String taskId) {
        StoredGenerationTask task = generationTaskRepository.findByIdForUser(taskId, currentUserId()).orElse(null);
        if (task == null) {
            throw notFound();
        }

        return new GenerationTaskStatusResponse(
                task.taskId,
                task.status,
                task.progress,
                task.errorCode,
                task.errorMessage,
                task.resultMemoryId
        );
    }

    private boolean isEmpty(List<String> values) {
        return values == null || values.isEmpty();
    }

    private CreateGenerationTaskResponse toCreateGenerationTaskResponse(StoredGenerationTask task) {
        return new CreateGenerationTaskResponse(
                task.taskId,
                task.status,
                task.quotaCharged,
                task.queuedAt
        );
    }

    private BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "common.not_found", "\u8d44\u6e90\u4e0d\u5b58\u5728\u6216\u5df2\u5220\u9664");
    }

    private String currentUserId() {
        return AuthContext.currentUserRequired().userId();
    }
}
