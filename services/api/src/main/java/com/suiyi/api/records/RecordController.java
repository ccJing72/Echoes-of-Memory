package com.suiyi.api.records;

import com.fasterxml.jackson.databind.JsonNode;
import com.suiyi.api.common.ApiResponse;
import com.suiyi.api.common.exception.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RecordController {

    private final RecordService recordService;

    public RecordController(RecordService recordService) {
        this.recordService = recordService;
    }

    @PostMapping("/api/v1/app/records")
    public ApiResponse<CreateRecordResponse> createRecord(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateRecordRequest request
    ) {
        return ApiResponse.success(recordService.createRecord(authorization, idempotencyKey, request));
    }

    @GetMapping("/api/v1/app/records")
    public ApiResponse<RecordListResponse> listRecords(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) OffsetDateTime startAt,
            @RequestParam(required = false) OffsetDateTime endAt,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ApiResponse.success(recordService.listRecords(authorization, type, startAt, endAt, cursor, limit));
    }

    @GetMapping("/api/v1/app/records/{recordId}")
    public ApiResponse<RecordDetailResponse> getRecord(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String recordId
    ) {
        return ApiResponse.success(recordService.getRecord(authorization, recordId));
    }

    @PatchMapping("/api/v1/app/records/{recordId}")
    public ApiResponse<UpdateRecordResponse> updateRecord(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String recordId,
            @RequestBody JsonNode request
    ) {
        return ApiResponse.success(recordService.updateRecord(authorization, recordId, UpdateRecordRequest.fromJson(request)));
    }

    @DeleteMapping("/api/v1/app/records/{recordId}")
    public ApiResponse<DeleteRecordResponse> deleteRecord(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String recordId,
            @RequestBody DeleteRecordRequest request
    ) {
        return ApiResponse.success(recordService.deleteRecord(authorization, recordId, request));
    }
}

record CreateRecordRequest(
        @NotBlank String type,
        String textContent,
        List<String> fileIds,
        String locationId,
        @NotNull OffsetDateTime occurredAt
) {
}

record CreateRecordResponse(
        String recordId,
        String type,
        String status,
        OffsetDateTime createdAt
) {
}

record RecordListResponse(
        List<RecordDetailResponse> items,
        PageInfo pageInfo
) {
}

record PageInfo(
        String nextCursor,
        boolean hasMore
) {
}

record RecordDetailResponse(
        String recordId,
        String type,
        String status,
        String textContent,
        List<String> fileIds,
        String locationId,
        OffsetDateTime occurredAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}

record UpdateRecordRequest(
        String textContent,
        List<String> fileIds,
        boolean locationIdPresent,
        String locationId,
        OffsetDateTime occurredAt
) {
    static UpdateRecordRequest fromJson(JsonNode request) {
        if (request == null || !request.isObject()) {
            throw invalidRequest();
        }

        String textContent = readTextValue(request, "textContent");
        List<String> fileIds = readFileIds(request);
        boolean locationIdPresent = request.has("locationId");
        String locationId = readTextValue(request, "locationId");
        OffsetDateTime occurredAt = readOccurredAt(request);

        return new UpdateRecordRequest(textContent, fileIds, locationIdPresent, locationId, occurredAt);
    }

    private static String readTextValue(JsonNode request, String fieldName) {
        JsonNode value = request.get(fieldName);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw invalidRequest();
        }
        return value.asText();
    }

    private static List<String> readFileIds(JsonNode request) {
        JsonNode value = request.get("fileIds");
        if (value == null) {
            return null;
        }
        if (value.isNull()) {
            return List.of();
        }
        if (!value.isArray()) {
            throw invalidRequest();
        }

        List<String> fileIds = new ArrayList<>();
        for (JsonNode fileId : value) {
            if (!fileId.isTextual()) {
                throw invalidRequest();
            }
            fileIds.add(fileId.asText());
        }
        return fileIds;
    }

    private static OffsetDateTime readOccurredAt(JsonNode request) {
        JsonNode value = request.get("occurredAt");
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw invalidRequest();
        }
        try {
            return OffsetDateTime.parse(value.asText()).withOffsetSameInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ex) {
            throw invalidRequest();
        }
    }

    private static BusinessException invalidRequest() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "common.invalid_request", "请求参数不合法");
    }
}

record UpdateRecordResponse(
        String recordId,
        OffsetDateTime updatedAt
) {
}

record DeleteRecordRequest(
        Boolean confirm
) {
}

record DeleteRecordResponse(
        String recordId,
        OffsetDateTime deletedAt
) {
}
