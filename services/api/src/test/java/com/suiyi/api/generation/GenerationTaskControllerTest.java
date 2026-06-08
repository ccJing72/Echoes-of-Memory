package com.suiyi.api.generation;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.suiyi.api.SuiyiApiApplication;
import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.auth.AuthenticatedUser;
import com.suiyi.api.common.auth.DevUserIds;
import com.suiyi.api.files.FileService;
import com.suiyi.api.locations.LocationService;
import com.suiyi.api.records.RecordService;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = SuiyiApiApplication.class)
@AutoConfigureMockMvc
class GenerationTaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldCreateGenerationTask() throws Exception {
        String fileId = createAvailablePhotoFile("generation-file-basic", "sha256-generation-file-basic");

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskType": "memory_text_image",
                                  "startDate": "2026-06-01",
                                  "endDate": "2026-06-04",
                                  "style": "healing",
                                  "sourceTypes": ["text", "photo"],
                                  "recordIds": [],
                                  "fileIds": ["%s"],
                                  "locationIds": [],
                                  "useLocation": false
                                }
                                """.formatted(fileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.taskId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.status", is("queued")))
                .andExpect(jsonPath("$.data.quotaCharged", is(true)))
                .andExpect(jsonPath("$.data.queuedAt", not(blankOrNullString())));
    }

    @Test
    void shouldReturnSameGenerationTaskForSameIdempotencyKey() throws Exception {
        String fileId = createAvailablePhotoFile(
                "generation-file-idempotent",
                "sha256-generation-file-idempotent"
        );

        String firstTaskId = createGenerationTask(
                "generation-create-idempotent",
                generationRequestWithFile(fileId),
                "Bearer access_test-token"
        );
        String secondTaskId = createGenerationTask(
                "generation-create-idempotent",
                generationRequestWithFile(fileId),
                "Bearer access_test-token"
        );

        assertEquals(firstTaskId, secondTaskId);
        mockMvc.perform(get("/api/v1/app/generation-tasks/{taskId}", secondTaskId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taskId", is(firstTaskId)));
    }

    @Test
    void shouldCreateOnlyOneGenerationTaskForConcurrentSameIdempotencyKey() throws Exception {
        GenerationTaskService service = new GenerationTaskService(
                mock(RecordService.class),
                mock(FileService.class),
                mock(LocationService.class),
                new InMemoryGenerationTaskRepository()
        );
        CreateGenerationTaskRequest request = generationTaskRequestWithRecordIds(List.of("record-1"));
        int requestCount = 64;
        ExecutorService executorService = Executors.newFixedThreadPool(requestCount);
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);
        Set<String> taskIds = ConcurrentHashMap.newKeySet();

        try {
            for (int i = 0; i < requestCount; i++) {
                executorService.submit(() -> {
                    ready.countDown();
                    start.await();
                    AuthContext.setCurrentUser(new AuthenticatedUser(DevUserIds.DEFAULT_USER_ID, "access_test-token"));
                    try {
                        taskIds.add(service.createGenerationTask(
                                "Bearer access_test-token",
                                "generation-concurrent-idempotent",
                                request
                        ).taskId());
                    } finally {
                        AuthContext.clear();
                    }
                    return null;
                });
            }

            assertEquals(true, ready.await(5, TimeUnit.SECONDS));
            start.countDown();
        } finally {
            executorService.shutdown();
        }

        assertEquals(true, executorService.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(1, taskIds.size());
    }

    @Test
    void shouldIsolateGenerationTaskIdempotencyKeyByUser() throws Exception {
        String firstFileId = createAvailablePhotoFile(
                "generation-file-same-key-user-a",
                "sha256-generation-file-same-key-a",
                "Bearer access_test-token"
        );
        String secondFileId = createAvailablePhotoFile(
                "generation-file-same-key-user-b",
                "sha256-generation-file-same-key-b",
                "Bearer access_user_other-user"
        );

        String firstTaskId = createGenerationTask(
                "generation-create-same-key-different-users",
                generationRequestWithFile(firstFileId),
                "Bearer access_test-token"
        );
        String secondTaskId = createGenerationTask(
                "generation-create-same-key-different-users",
                generationRequestWithFile(secondFileId),
                "Bearer access_user_other-user"
        );

        assertNotEquals(firstTaskId, secondTaskId);
    }

    @Test
    void shouldValidateInputBeforeReturningIdempotentGenerationTask() throws Exception {
        String fileId = createAvailablePhotoFile(
                "generation-file-idempotent-validation",
                "sha256-generation-file-idempotent-validation"
        );

        createGenerationTask(
                "generation-create-idempotent-validation",
                generationRequestWithFile(fileId),
                "Bearer access_test-token"
        );

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-create-idempotent-validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskType": "memory_text_image",
                                  "startDate": "2026-06-01",
                                  "endDate": "2026-06-04",
                                  "style": "healing",
                                  "sourceTypes": [],
                                  "recordIds": [],
                                  "fileIds": [],
                                  "locationIds": [],
                                  "useLocation": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("generation.input_empty")));
    }

    @Test
    void shouldCreateGenerationTaskWithCurrentUsersRecord() throws Exception {
        String recordId = createTextRecord("generation-record-current-user", "current user record");

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-current-record")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithRecord(recordId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("queued")));
    }

    @Test
    void shouldRejectOtherUsersRecordForGenerationTask() throws Exception {
        String recordId = createTextRecord(
                "generation-record-other-user",
                "other user record",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-other-record")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithRecord(recordId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedRecordForGenerationTask() throws Exception {
        String recordId = createTextRecord("generation-record-deleted", "deleted record");

        mockMvc.perform(delete("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-deleted-record")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithRecord(recordId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectMissingRecordForGenerationTask() throws Exception {
        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-missing-record")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithRecord("missing-record")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldCreateGenerationTaskWithCurrentUsersAvailableFile() throws Exception {
        String fileId = createAvailablePhotoFile("generation-file-current-user", "sha256-generation-file-current");

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-current-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithFile(fileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("queued")));
    }

    @Test
    void shouldRejectOtherUsersFileForGenerationTask() throws Exception {
        String fileId = createAvailablePhotoFile(
                "generation-file-other-user",
                "sha256-generation-file-other",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-other-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithFile(fileId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedFileForGenerationTask() throws Exception {
        String fileId = createAvailablePhotoFile("generation-file-deleted", "sha256-generation-file-deleted");

        mockMvc.perform(delete("/api/v1/app/files/{fileId}", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-deleted-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithFile(fileId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectPendingFileForGenerationTask() throws Exception {
        String fileId = issuePhotoUploadToken(
                "generation-file-pending",
                "sha256-generation-file-pending",
                "Bearer access_test-token"
        );

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-pending-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithFile(fileId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.upload_not_completed")));
    }

    @Test
    void shouldRejectOtherUsersPendingFileForGenerationTask() throws Exception {
        String fileId = issuePhotoUploadToken(
                "generation-file-other-user-pending",
                "sha256-generation-file-other-pending",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-other-pending-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithFile(fileId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectMissingFileForGenerationTask() throws Exception {
        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-missing-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithFile("missing-file")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldCreateGenerationTaskWhenRecordIdsOmitted() throws Exception {
        String fileId = createAvailablePhotoFile("generation-file-records-omitted", "sha256-generation-file-omitted");

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-without-record-ids")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskType": "memory_text_image",
                                  "startDate": "2026-06-01",
                                  "endDate": "2026-06-04",
                                  "style": "healing",
                                  "sourceTypes": ["photo"],
                                  "fileIds": ["%s"],
                                  "locationIds": [],
                                  "useLocation": false
                                }
                                """.formatted(fileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("queued")));
    }

    @Test
    void shouldCreateGenerationTaskWithCurrentUsersLocation() throws Exception {
        String locationId = createLocation("generation-location-current", "生成可用地点");

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithLocation(locationId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("queued")));
    }

    @Test
    void shouldRejectOtherUsersLocationForGenerationTask() throws Exception {
        String locationId = createLocation(
                "generation-location-other-user",
                "他人的生成地点",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-other-location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithLocation(locationId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedLocationForGenerationTask() throws Exception {
        String locationId = createLocation("generation-location-deleted", "已删除生成地点");

        mockMvc.perform(delete("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-with-deleted-location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(generationRequestWithLocation(locationId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldGetGenerationTaskStatus() throws Exception {
        String fileId = createAvailablePhotoFile("generation-file-status", "sha256-generation-file-status");
        String taskId = createGenerationTask(
                "generation-create-status",
                generationRequestWithFile(fileId),
                "Bearer access_test-token"
        );

        mockMvc.perform(get("/api/v1/app/generation-tasks/{taskId}", taskId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.taskId", is(taskId)))
                .andExpect(jsonPath("$.data.status", is("queued")))
                .andExpect(jsonPath("$.data.progress", is(0)));
    }

    @Test
    void shouldRejectMissingGenerationTaskStatus() throws Exception {
        mockMvc.perform(get("/api/v1/app/generation-tasks/missing-task")
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectOtherUsersGenerationTaskStatus() throws Exception {
        String fileId = createAvailablePhotoFile(
                "generation-file-other-task-owner",
                "sha256-generation-file-other-task",
                "Bearer access_user_other-user"
        );
        String taskId = createGenerationTask(
                "generation-create-other-owner",
                generationRequestWithFile(fileId),
                "Bearer access_user_other-user"
        );

        mockMvc.perform(get("/api/v1/app/generation-tasks/{taskId}", taskId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectGenerationTaskWithoutInput() throws Exception {
        mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "generation-empty-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskType": "memory_text_image",
                                  "startDate": "2026-06-01",
                                  "endDate": "2026-06-04",
                                  "style": "healing",
                                  "sourceTypes": [],
                                  "recordIds": [],
                                  "fileIds": [],
                                  "locationIds": [],
                                  "useLocation": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("generation.input_empty")));
    }

    private String createLocation(String idempotencyKey, String name) throws Exception {
        return createLocation(idempotencyKey, name, "Bearer access_test-token");
    }

    private String createTextRecord(String idempotencyKey, String textContent) throws Exception {
        return createTextRecord(idempotencyKey, textContent, "Bearer access_test-token");
    }

    private String createAvailablePhotoFile(String idempotencyKeyPrefix, String checksum) throws Exception {
        return createAvailablePhotoFile(idempotencyKeyPrefix, checksum, "Bearer access_test-token");
    }

    private String createAvailablePhotoFile(String idempotencyKeyPrefix, String checksum, String authorization) throws Exception {
        String fileId = issuePhotoUploadToken(idempotencyKeyPrefix + "-upload", checksum, authorization);

        mockMvc.perform(post("/api/v1/app/files/complete")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKeyPrefix + "-complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completeFileRequest(fileId, checksum)))
                .andExpect(status().isOk());

        return fileId;
    }

    private String issuePhotoUploadToken(String idempotencyKey, String checksum, String authorization) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/files/upload-token")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileType": "photo",
                                  "mimeType": "image/jpeg",
                                  "sizeBytes": 204800,
                                  "checksum": "%s",
                                  "width": 1280,
                                  "height": 960
                                }
                                """.formatted(checksum)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.fileId");
    }

    private String createGenerationTask(String idempotencyKey, String requestBody, String authorization) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/generation-tasks")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.taskId");
    }

    private String createTextRecord(String idempotencyKey, String textContent, String authorization) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "%s",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """.formatted(textContent)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.recordId");
    }

    private String createLocation(String idempotencyKey, String name, String authorization) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "latitude": 30.246026,
                                  "longitude": 120.150717,
                                  "address": "浙江省杭州市西湖区",
                                  "placeType": "scenic",
                                  "source": "manual",
                                  "startedAt": "2026-06-04T18:00:00+08:00",
                                  "endedAt": "2026-06-04T19:00:00+08:00"
                                }
                                """.formatted(name)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.locationId");
    }

    private String generationRequestWithLocation(String locationId) {
        return """
                {
                  "taskType": "memory_text_image",
                  "startDate": "2026-06-01",
                  "endDate": "2026-06-04",
                  "style": "healing",
                  "sourceTypes": ["location"],
                  "recordIds": [],
                  "fileIds": [],
                  "locationIds": ["%s"],
                  "useLocation": true
                }
                """.formatted(locationId);
    }

    private String generationRequestWithFile(String fileId) {
        return """
                {
                  "taskType": "memory_text_image",
                  "startDate": "2026-06-01",
                  "endDate": "2026-06-04",
                  "style": "healing",
                  "sourceTypes": ["photo"],
                  "recordIds": [],
                  "fileIds": ["%s"],
                  "locationIds": [],
                  "useLocation": false
                }
                """.formatted(fileId);
    }

    private String generationRequestWithRecord(String recordId) {
        return """
                {
                  "taskType": "memory_text_image",
                  "startDate": "2026-06-01",
                  "endDate": "2026-06-04",
                  "style": "healing",
                  "sourceTypes": ["text"],
                  "recordIds": ["%s"],
                  "fileIds": [],
                  "locationIds": [],
                  "useLocation": false
                }
                """.formatted(recordId);
    }

    private String completeFileRequest(String fileId, String checksum) {
        return """
                {
                  "fileId": "%s",
                  "checksum": "%s",
                  "sizeBytes": 204800,
                  "takenAt": "2026-06-04T18:20:00+08:00"
                }
                """.formatted(fileId, checksum);
    }

    private CreateGenerationTaskRequest generationTaskRequestWithRecordIds(List<String> recordIds) {
        return new CreateGenerationTaskRequest(
                "memory_text_image",
                LocalDate.parse("2026-06-01"),
                LocalDate.parse("2026-06-04"),
                "healing",
                List.of("text"),
                recordIds,
                List.of(),
                List.of(),
                false
        );
    }

}
