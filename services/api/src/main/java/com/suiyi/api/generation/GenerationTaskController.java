package com.suiyi.api.generation;

import com.suiyi.api.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenerationTaskController {

    private final GenerationTaskService generationTaskService;

    public GenerationTaskController(GenerationTaskService generationTaskService) {
        this.generationTaskService = generationTaskService;
    }

    @PostMapping("/api/v1/app/generation-tasks")
    public ApiResponse<CreateGenerationTaskResponse> createGenerationTask(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateGenerationTaskRequest request
    ) {
        return ApiResponse.success(generationTaskService.createGenerationTask(authorization, idempotencyKey, request));
    }

    @GetMapping("/api/v1/app/generation-tasks/{taskId}")
    public ApiResponse<GenerationTaskStatusResponse> getGenerationTaskStatus(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String taskId
    ) {
        return ApiResponse.success(generationTaskService.getGenerationTaskStatus(authorization, taskId));
    }
}

record CreateGenerationTaskRequest(
        @NotBlank String taskType,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotBlank String style,
        List<String> sourceTypes,
        List<String> recordIds,
        List<String> fileIds,
        List<String> locationIds,
        boolean useLocation
) {
}

record CreateGenerationTaskResponse(
        String taskId,
        String status,
        boolean quotaCharged,
        OffsetDateTime queuedAt
) {
}

record GenerationTaskStatusResponse(
        String taskId,
        String status,
        int progress,
        String errorCode,
        String errorMessage,
        String resultMemoryId
) {
}
