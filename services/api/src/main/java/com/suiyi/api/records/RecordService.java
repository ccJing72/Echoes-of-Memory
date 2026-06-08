package com.suiyi.api.records;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.exception.BusinessException;
import com.suiyi.api.files.FileService;
import com.suiyi.api.locations.LocationService;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RecordService {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");

    private final FileService fileService;
    private final LocationService locationService;
    private final RecordRepository recordRepository;

    public RecordService(FileService fileService, LocationService locationService) {
        this(fileService, locationService, new InMemoryRecordRepository());
    }

    @Autowired
    public RecordService(FileService fileService, LocationService locationService, RecordRepository recordRepository) {
        this.fileService = fileService;
        this.locationService = locationService;
        this.recordRepository = recordRepository;
    }

    public synchronized CreateRecordResponse createRecord(
            String authorization,
            String idempotencyKey,
            CreateRecordRequest request
    ) {
        if ("text".equals(request.type()) && (request.textContent() == null || request.textContent().isBlank())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "record.content_empty", "写点内容后再保存");
        }
        validateRecordBindings(request.fileIds(), request.locationId());

        String userId = currentUserId();
        String idempotencyScope = userId + ":" + idempotencyKey;
        StoredRecord existingRecord = recordRepository.findByIdempotencyScope(idempotencyScope).orElse(null);
        if (existingRecord != null) {
            return toCreateRecordResponse(existingRecord);
        }

        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        StoredRecord record = new StoredRecord(
                UUID.randomUUID().toString(),
                userId,
                request.type(),
                "active",
                request.textContent(),
                normalizedFileIds(request.fileIds()),
                request.locationId(),
                request.occurredAt(),
                now,
                now,
                null
        );
        recordRepository.saveCreatedRecord(record, idempotencyScope);

        return toCreateRecordResponse(record);
    }

    public RecordListResponse listRecords(
            String authorization,
            String type,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String cursor,
            int limit
    ) {
        if (startAt != null && endAt != null && endAt.isBefore(startAt)) {
            throw invalidRequest();
        }

        String userId = currentUserId();
        int safeLimit = Math.max(1, Math.min(limit, 50));
        RecordCursor parsedCursor = parseCursor(cursor);
        List<StoredRecord> records = recordRepository.findActiveRecordsForUser(
                userId,
                type,
                startAt,
                endAt,
                parsedCursor == null ? null : parsedCursor.occurredAt,
                parsedCursor == null ? null : parsedCursor.recordId,
                safeLimit + 1
        );
        boolean hasMore = records.size() > safeLimit;
        List<RecordDetailResponse> items = records.stream()
                .limit(safeLimit)
                .map(this::toRecordDetailResponse)
                .toList();

        String nextCursor = hasMore ? encodeCursor(records.get(safeLimit - 1)) : null;
        return new RecordListResponse(items, new PageInfo(nextCursor, hasMore));
    }

    public RecordDetailResponse getRecord(String authorization, String recordId) {
        return toRecordDetailResponse(findActiveRecordForCurrentUser(recordId));
    }

    public synchronized UpdateRecordResponse updateRecord(
            String authorization,
            String recordId,
            UpdateRecordRequest request
    ) {
        StoredRecord record = findActiveRecordForCurrentUser(recordId);
        if ("text".equals(record.type) && request.textContent() != null && request.textContent().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "record.content_empty", "写点内容后再保存");
        }

        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        validateRecordBindings(request.fileIds(), request.locationId());
        if (request.textContent() != null) {
            record.textContent = request.textContent();
        }
        if (request.fileIds() != null) {
            record.fileIds = normalizedFileIds(request.fileIds());
        }
        if (request.locationIdPresent()) {
            record.locationId = request.locationId();
        }
        if (request.occurredAt() != null) {
            record.occurredAt = request.occurredAt();
        }
        record.updatedAt = now;
        recordRepository.save(record);

        return new UpdateRecordResponse(record.recordId, record.updatedAt);
    }

    public synchronized DeleteRecordResponse deleteRecord(
            String authorization,
            String recordId,
            DeleteRecordRequest request
    ) {
        if (request == null || !Boolean.TRUE.equals(request.confirm())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "common.invalid_request", "请求参数不合法");
        }

        StoredRecord record = findActiveRecordForCurrentUser(recordId);
        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        record.status = "deleted";
        record.deletedAt = now;
        record.updatedAt = now;
        recordRepository.save(record);

        return new DeleteRecordResponse(record.recordId, record.deletedAt);
    }

    public void validateActiveRecordsForCurrentUser(List<String> recordIds) {
        if (recordIds == null || recordIds.isEmpty()) {
            return;
        }

        for (String recordId : recordIds) {
            if (recordId == null || recordId.isBlank()) {
                throw invalidRequest();
            }
            findActiveRecordForCurrentUser(recordId);
        }
    }

    private StoredRecord findActiveRecordForCurrentUser(String recordId) {
        StoredRecord record = recordRepository.findActiveByIdForUser(recordId, currentUserId()).orElse(null);
        if (record == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "common.not_found", "资源不存在或已删除");
        }
        return record;
    }

    private BusinessException invalidRequest() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "common.invalid_request", "请求参数不合法");
    }

    private void validateRecordBindings(List<String> fileIds, String locationId) {
        fileService.validateAvailableFilesForCurrentUser(fileIds);
        if (locationId != null) {
            if (locationId.isBlank()) {
                throw invalidRequest();
            }
            locationService.validateActiveLocationsForCurrentUser(List.of(locationId));
        }
    }

    private List<String> normalizedFileIds(List<String> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        return List.copyOf(new LinkedHashSet<>(fileIds));
    }

    private String encodeCursor(StoredRecord record) {
        String rawCursor = record.occurredAt + "|" + record.recordId;
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawCursor.getBytes(StandardCharsets.UTF_8));
    }

    private RecordCursor parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String rawCursor = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = rawCursor.split("\\|", 2);
            if (parts.length != 2 || parts[1].isBlank()) {
                throw invalidRequest();
            }
            return new RecordCursor(OffsetDateTime.parse(parts[0]), parts[1]);
        } catch (IllegalArgumentException | DateTimeException ex) {
            throw invalidRequest();
        }
    }

    private CreateRecordResponse toCreateRecordResponse(StoredRecord record) {
        return new CreateRecordResponse(record.recordId, record.type, record.status, record.createdAt);
    }

    private RecordDetailResponse toRecordDetailResponse(StoredRecord record) {
        return new RecordDetailResponse(
                record.recordId,
                record.type,
                record.status,
                record.textContent,
                record.fileIds,
                record.locationId,
                record.occurredAt,
                record.createdAt,
                record.updatedAt
        );
    }

    private String currentUserId() {
        return AuthContext.currentUserRequired().userId();
    }

    private record RecordCursor(
            OffsetDateTime occurredAt,
            String recordId
    ) {
    }
}
