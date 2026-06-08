package com.suiyi.api.records;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.suiyi.api.SuiyiApiApplication;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = SuiyiApiApplication.class)
@AutoConfigureMockMvc
class RecordControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldCreateTextRecordWithIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "今天傍晚的风很舒服。",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.recordId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.type", is("text")))
                .andExpect(jsonPath("$.data.status", is("active")))
                .andExpect(jsonPath("$.data.createdAt", not(blankOrNullString())));
    }

    @Test
    void shouldRejectEmptyTextRecord() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-empty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("record.content_empty")));
    }

    @Test
    void shouldReturnSameRecordForSameIdempotencyKey() throws Exception {
        String firstRecordId = createTextRecord("record-create-idempotent", "第一次提交");
        String secondRecordId = createTextRecord("record-create-idempotent", "第二次提交");

        mockMvc.perform(get("/api/v1/app/records/{recordId}", secondRecordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordId", is(firstRecordId)))
                .andExpect(jsonPath("$.data.textContent", is("第一次提交")));
    }

    @Test
    void shouldCreateRecordWithAvailableFileAndLocation() throws Exception {
        String fileId = createAvailablePhotoFile(
                "record-create-bind-file",
                "sha256-record-create-bind-file"
        );
        String locationId = createLocation("record-create-bind-location", "绑定地点");

        String recordId = createTextRecordWithBindings(
                "record-create-with-bindings",
                "带照片和地点的记录",
                fileId,
                locationId
        );

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileIds[0]", is(fileId)))
                .andExpect(jsonPath("$.data.locationId", is(locationId)));
    }

    @Test
    void shouldRejectPendingFileWhenCreatingRecord() throws Exception {
        String fileId = issuePhotoUploadToken(
                "record-create-pending-file",
                "sha256-record-create-pending-file",
                "Bearer access_test-token"
        );

        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-with-pending-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textRecordWithBindingsRequest("待上传文件不能绑定", fileId, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.upload_not_completed")));
    }

    @Test
    void shouldRejectOtherUsersFileWhenCreatingRecord() throws Exception {
        String fileId = createAvailablePhotoFile(
                "record-create-other-user-file",
                "sha256-record-create-other-user-file",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-with-other-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textRecordWithBindingsRequest("他人文件不能绑定", fileId, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedFileWhenCreatingRecord() throws Exception {
        String fileId = createAvailablePhotoFile(
                "record-create-deleted-file",
                "sha256-record-create-deleted-file"
        );

        mockMvc.perform(delete("/api/v1/app/files/{fileId}", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-with-deleted-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textRecordWithBindingsRequest("已删除文件不能绑定", fileId, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedLocationWhenCreatingRecord() throws Exception {
        String locationId = createLocation("record-create-deleted-location", "已删除绑定地点");

        mockMvc.perform(delete("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-with-deleted-location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textRecordWithBindingsRequest("已删除地点不能绑定", null, locationId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectOtherUsersLocationWhenCreatingRecord() throws Exception {
        String locationId = createLocation(
                "record-create-other-user-location",
                "他人绑定地点",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-with-other-location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textRecordWithBindingsRequest("他人地点不能绑定", null, locationId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldListCreatedRecords() throws Exception {
        String recordId = createTextRecordAt(
                "record-list-1",
                "列表里应该能看到我",
                "2026-08-01T08:00:00+08:00"
        );

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-08-01T00:00:00+08:00")
                        .param("endAt", "2026-08-01T23:59:59+08:00")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.items[0].recordId", is(recordId)))
                .andExpect(jsonPath("$.data.items[0].textContent", is("列表里应该能看到我")))
                .andExpect(jsonPath("$.data.pageInfo.hasMore", is(false)));
    }

    @Test
    void shouldFilterRecordsByOccurredAtRange() throws Exception {
        String beforeRecordId = createTextRecordAt(
                "record-list-range-before",
                "范围外较早记录",
                "2026-06-01T09:00:00+08:00"
        );
        String insideRecordId = createTextRecordAt(
                "record-list-range-inside",
                "范围内记录",
                "2026-06-03T12:00:00+08:00"
        );
        String afterRecordId = createTextRecordAt(
                "record-list-range-after",
                "范围外较晚记录",
                "2026-06-05T20:00:00+08:00"
        );

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-06-02T00:00:00+08:00")
                        .param("endAt", "2026-06-04T23:59:59+08:00")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(insideRecordId)))
                .andExpect(content().string(not(containsString(beforeRecordId))))
                .andExpect(content().string(not(containsString(afterRecordId))));
    }

    @Test
    void shouldRejectRecordListWhenEndAtBeforeStartAt() throws Exception {
        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-06-04T00:00:00+08:00")
                        .param("endAt", "2026-06-03T00:00:00+08:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectInvalidRecordListCursor() throws Exception {
        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("cursor", "not-a-valid-cursor"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectMalformedRecordListCursorPayload() throws Exception {
        String malformedCursor = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("not-a-date|record-id".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("cursor", malformedCursor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldListRecordsWithCursorPagination() throws Exception {
        String firstRecordId = createTextRecordAt(
                "record-list-cursor-1",
                "游标第一页记录",
                "2026-06-02T10:00:00+08:00"
        );
        String secondRecordId = createTextRecordAt(
                "record-list-cursor-2",
                "游标第二页记录",
                "2026-06-02T11:00:00+08:00"
        );

        MvcResult firstPage = mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-06-02T00:00:00+08:00")
                        .param("endAt", "2026-06-02T23:59:59+08:00")
                        .param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].recordId", is(secondRecordId)))
                .andExpect(jsonPath("$.data.pageInfo.hasMore", is(true)))
                .andExpect(jsonPath("$.data.pageInfo.nextCursor", not(blankOrNullString())))
                .andReturn();

        String nextCursor = JsonPath.read(firstPage.getResponse().getContentAsString(), "$.data.pageInfo.nextCursor");

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-06-02T00:00:00+08:00")
                        .param("endAt", "2026-06-02T23:59:59+08:00")
                        .param("limit", "1")
                        .param("cursor", nextCursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].recordId", is(firstRecordId)))
                .andExpect(jsonPath("$.data.pageInfo.hasMore", is(false)));
    }

    @Test
    void shouldListRecordsOrderedByOccurredAtDescending() throws Exception {
        String laterOccurredRecordId = createTextRecordAt(
                "record-list-order-later-occurred",
                "later occurred record",
                "2026-07-11T09:00:00+08:00"
        );
        String earlierOccurredRecordId = createTextRecordAt(
                "record-list-order-earlier-occurred",
                "earlier occurred record",
                "2026-07-10T09:00:00+08:00"
        );

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-07-10T00:00:00+08:00")
                        .param("endAt", "2026-07-11T23:59:59+08:00")
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].recordId", is(laterOccurredRecordId)))
                .andExpect(jsonPath("$.data.items[1].recordId", is(earlierOccurredRecordId)));
    }

    @Test
    void shouldRejectInvalidRecordListStartAt() throws Exception {
        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "bad-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectInvalidRecordListLimit() throws Exception {
        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldReturnRecordDetail() throws Exception {
        String recordId = createTextRecord("record-detail-1", "详情里应该能看到我");

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.recordId", is(recordId)))
                .andExpect(jsonPath("$.data.type", is("text")))
                .andExpect(jsonPath("$.data.textContent", is("详情里应该能看到我")))
                .andExpect(jsonPath("$.data.status", is("active")))
                .andExpect(jsonPath("$.data.createdAt", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.updatedAt", not(blankOrNullString())));
    }

    @Test
    void shouldUpdateTextRecord() throws Exception {
        String recordId = createTextRecord("record-update-1", "更新前");

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "textContent": "更新后",
                                  "occurredAt": "2026-06-04T19:30:00+08:00"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.recordId", is(recordId)))
                .andExpect(jsonPath("$.data.updatedAt", not(blankOrNullString())));

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.textContent", is("更新后")))
                .andExpect(jsonPath("$.data.occurredAt", is("2026-06-04T11:30:00Z")));
    }

    @Test
    void shouldUpdateRecordBindings() throws Exception {
        String recordId = createTextRecord("record-update-bindings", "更新绑定前");
        String fileId = createAvailablePhotoFile(
                "record-update-bind-file",
                "sha256-record-update-bind-file"
        );
        String locationId = createLocation("record-update-bind-location", "更新绑定地点");

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileIds": ["%s"],
                                  "locationId": "%s"
                                }
                                """.formatted(fileId, locationId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.recordId", is(recordId)));

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileIds[0]", is(fileId)))
                .andExpect(jsonPath("$.data.locationId", is(locationId)));
    }

    @Test
    void shouldRejectPendingFileWhenUpdatingRecordBindings() throws Exception {
        String recordId = createTextRecord("record-update-pending-file", "更新待上传文件前");
        String fileId = issuePhotoUploadToken(
                "record-update-pending-file-upload",
                "sha256-record-update-pending-file",
                "Bearer access_test-token"
        );

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileIds": ["%s"]
                                }
                                """.formatted(fileId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.upload_not_completed")));
    }

    @Test
    void shouldRejectOtherUsersFileWhenUpdatingRecordBindings() throws Exception {
        String recordId = createTextRecord("record-update-other-file", "更新他人文件前");
        String fileId = createAvailablePhotoFile(
                "record-update-other-user-file",
                "sha256-record-update-other-user-file",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileIds": ["%s"]
                                }
                                """.formatted(fileId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedFileWhenUpdatingRecordBindings() throws Exception {
        String recordId = createTextRecord("record-update-deleted-file", "更新已删除文件前");
        String fileId = createAvailablePhotoFile(
                "record-update-deleted-file",
                "sha256-record-update-deleted-file"
        );

        mockMvc.perform(delete("/api/v1/app/files/{fileId}", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileIds": ["%s"]
                                }
                                """.formatted(fileId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectOtherUsersLocationWhenUpdatingRecordBindings() throws Exception {
        String recordId = createTextRecord("record-update-other-location", "更新他人地点前");
        String locationId = createLocation(
                "record-update-other-user-location",
                "他人更新地点",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "locationId": "%s"
                                }
                                """.formatted(locationId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectDeletedLocationWhenUpdatingRecordBindings() throws Exception {
        String recordId = createTextRecord("record-update-deleted-location", "更新已删除地点前");
        String locationId = createLocation("record-update-deleted-location-bind", "已删除更新地点");

        mockMvc.perform(delete("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "locationId": "%s"
                                }
                                """.formatted(locationId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldClearRecordBindingsWhenUpdatingRecord() throws Exception {
        String fileId = createAvailablePhotoFile(
                "record-update-clear-file",
                "sha256-record-update-clear-file"
        );
        String locationId = createLocation("record-update-clear-location", "待清空地点");
        String recordId = createTextRecordWithBindings(
                "record-update-clear-bindings",
                "清空绑定前",
                fileId,
                locationId
        );

        mockMvc.perform(patch("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileIds": [],
                                  "locationId": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileIds.length()", is(0)))
                .andExpect(jsonPath("$.data.locationId").doesNotExist());
    }

    @Test
    void shouldDeduplicateFileIdsWhenCreatingRecord() throws Exception {
        String fileId = createAvailablePhotoFile(
                "record-create-duplicate-file",
                "sha256-record-create-duplicate-file"
        );

        MvcResult result = mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "record-create-with-duplicate-file")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "重复文件去重",
                                  "fileIds": ["%s", "%s"],
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """.formatted(fileId, fileId)))
                .andExpect(status().isOk())
                .andReturn();

        String recordId = JsonPath.read(result.getResponse().getContentAsString(), "$.data.recordId");
        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileIds.length()", is(1)))
                .andExpect(jsonPath("$.data.fileIds[0]", is(fileId)));
    }

    @Test
    void shouldSoftDeleteTextRecord() throws Exception {
        String recordId = createTextRecord("record-delete-1", "删除后不应该能看到我");

        mockMvc.perform(delete("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.recordId", is(recordId)))
                .andExpect(jsonPath("$.data.deletedAt", not(blankOrNullString())));

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(recordId))));
    }

    @Test
    void shouldNotReadOtherUsersRecord() throws Exception {
        String recordId = createTextRecordAs(
                "record-other-user-1",
                "别人的记录",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(get("/api/v1/app/records/{recordId}", recordId)
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldNotListOtherUsersRecord() throws Exception {
        String recordId = createTextRecordAs(
                "record-other-user-list-1",
                "列表里不应该看到别人的记录",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(get("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(recordId))));
    }

    private String createTextRecord(String idempotencyKey, String textContent) throws Exception {
        return createTextRecordAt(idempotencyKey, textContent, "2026-06-04T18:30:00+08:00");
    }

    private String createTextRecordAt(String idempotencyKey, String textContent, String occurredAt) throws Exception {
        return createTextRecord(idempotencyKey, textContent, occurredAt, "Bearer access_test-token");
    }

    private String createTextRecordAs(String idempotencyKey, String textContent, String authorization) throws Exception {
        return createTextRecord(idempotencyKey, textContent, "2026-06-04T18:30:00+08:00", authorization);
    }

    private String createTextRecordWithBindings(
            String idempotencyKey,
            String textContent,
            String fileId,
            String locationId
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textRecordWithBindingsRequest(textContent, fileId, locationId)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.recordId");
    }

    private String createTextRecord(
            String idempotencyKey,
            String textContent,
            String occurredAt,
            String authorization
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "%s",
                                  "occurredAt": "%s"
                                }
                                """.formatted(textContent, occurredAt)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.recordId");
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

    private String createLocation(String idempotencyKey, String name) throws Exception {
        return createLocation(idempotencyKey, name, "Bearer access_test-token");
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

    private String textRecordWithBindingsRequest(String textContent, String fileId, String locationId) {
        String fileIdsJson = fileId == null ? "[]" : "[\"%s\"]".formatted(fileId);
        String locationIdJson = locationId == null ? "null" : "\"%s\"".formatted(locationId);
        return """
                {
                  "type": "text",
                  "textContent": "%s",
                  "fileIds": %s,
                  "locationId": %s,
                  "occurredAt": "2026-06-04T18:30:00+08:00"
                }
                """.formatted(textContent, fileIdsJson, locationIdJson);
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
}
