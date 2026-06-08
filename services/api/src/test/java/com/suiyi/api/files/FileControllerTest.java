package com.suiyi.api.files;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.suiyi.api.SuiyiApiApplication;
import com.suiyi.api.common.auth.DevUserIds;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = SuiyiApiApplication.class)
@AutoConfigureMockMvc
class FileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldIssueUploadToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/files/upload-token")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-upload-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileType": "photo",
                                  "mimeType": "image/jpeg",
                                  "sizeBytes": 204800,
                                  "checksum": "sha256-demo",
                                  "width": 1280,
                                  "height": 960
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.fileId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.fileId", matchesPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")))
                .andExpect(jsonPath("$.data.bucket", is("suiyi-private-dev")))
                .andExpect(jsonPath("$.data.objectKey", startsWith("users/" + DevUserIds.DEFAULT_USER_ID + "/")))
                .andExpect(jsonPath("$.data.uploadUrl", startsWith("https://upload.suiyi.local/")))
                .andExpect(jsonPath("$.data.headers['Content-Type']", is("image/jpeg")))
                .andExpect(jsonPath("$.data.expiresAt", not(blankOrNullString())));
    }

    @Test
    void shouldCompleteUploadedFile() throws Exception {
        String fileId = issuePhotoUploadToken("file-upload-complete-1", "sha256-demo", 204800);

        mockMvc.perform(post("/api/v1/app/files/complete")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-complete-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completeRequest(fileId, "sha256-demo", 204800)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.fileId", is(fileId)))
                .andExpect(jsonPath("$.data.storageStatus", is("available")))
                .andExpect(jsonPath("$.data.downloadUrlExpiresAt", not(blankOrNullString())));
    }

    @Test
    void shouldReturnDownloadUrlForAvailableFile() throws Exception {
        String fileId = createAvailablePhotoFile("file-download-available", "sha256-download-available");

        mockMvc.perform(get("/api/v1/app/files/{fileId}/download-url", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .param("variant", "original"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.fileId", is(fileId)))
                .andExpect(jsonPath("$.data.downloadUrl", startsWith("https://download.suiyi.local/suiyi-private-dev/users/" + DevUserIds.DEFAULT_USER_ID + "/photo/")))
                .andExpect(jsonPath("$.data.expiresAt", not(blankOrNullString())));
    }

    @Test
    void shouldRejectPendingFileDownload() throws Exception {
        String fileId = issuePhotoUploadToken("file-download-pending", "sha256-download-pending", 204800);

        mockMvc.perform(get("/api/v1/app/files/{fileId}/download-url", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .param("variant", "original"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.upload_not_completed")));
    }

    @Test
    void shouldRejectOtherUsersFileDownload() throws Exception {
        String fileId = createAvailablePhotoFile(
                "file-download-other-user",
                "sha256-download-other-user",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(get("/api/v1/app/files/{fileId}/download-url", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .param("variant", "original"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldDeleteAvailableFile() throws Exception {
        String fileId = createAvailablePhotoFile("file-delete-available", "sha256-delete-available");

        mockMvc.perform(delete("/api/v1/app/files/{fileId}", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.fileId", is(fileId)))
                .andExpect(jsonPath("$.data.deletedAt", not(blankOrNullString())));

        mockMvc.perform(get("/api/v1/app/files/{fileId}/download-url", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .param("variant", "original"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectFileDeleteWithoutConfirm() throws Exception {
        String fileId = createAvailablePhotoFile("file-delete-without-confirm", "sha256-delete-without-confirm");

        mockMvc.perform(delete("/api/v1/app/files/{fileId}", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectOtherUsersFileDelete() throws Exception {
        String fileId = createAvailablePhotoFile(
                "file-delete-other-user",
                "sha256-delete-other-user",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(delete("/api/v1/app/files/{fileId}", fileId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")));
    }

    @Test
    void shouldRejectMimeTypeMismatch() throws Exception {
        mockMvc.perform(post("/api/v1/app/files/upload-token")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-upload-mime-mismatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileType": "photo",
                                  "mimeType": "application/javascript",
                                  "sizeBytes": 204800,
                                  "checksum": "sha256-demo",
                                  "width": 1280,
                                  "height": 960
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.mime_not_allowed")));
    }

    @Test
    void shouldRejectOversizedUploadToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/files/upload-token")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-upload-oversized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileType": "photo",
                                  "mimeType": "image/jpeg",
                                  "sizeBytes": 31457281,
                                  "checksum": "sha256-demo",
                                  "width": 1280,
                                  "height": 960
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.size_exceeded")));
    }

    @Test
    void shouldRejectOversizedAudioUploadToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/files/upload-token")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-upload-audio-oversized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileType": "audio",
                                  "mimeType": "audio/mpeg",
                                  "sizeBytes": 52428801,
                                  "checksum": "sha256-demo",
                                  "durationMs": 120000
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.size_exceeded")));
    }

    @Test
    void shouldRejectCompleteWhenChecksumMismatch() throws Exception {
        String fileId = issuePhotoUploadToken("file-upload-checksum-mismatch", "sha256-demo", 204800);

        mockMvc.perform(post("/api/v1/app/files/complete")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-complete-checksum-mismatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completeRequest(fileId, "sha256-other", 204800)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.upload_not_completed")));
    }

    @Test
    void shouldRejectCompleteWhenSizeMismatch() throws Exception {
        String fileId = issuePhotoUploadToken("file-upload-size-mismatch", "sha256-demo", 204800);

        mockMvc.perform(post("/api/v1/app/files/complete")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "file-complete-size-mismatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completeRequest(fileId, "sha256-demo", 1024)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("file.upload_not_completed")));
    }

    private String createAvailablePhotoFile(String idempotencyKeyPrefix, String checksum) throws Exception {
        return createAvailablePhotoFile(idempotencyKeyPrefix, checksum, "Bearer access_test-token");
    }

    private String createAvailablePhotoFile(String idempotencyKeyPrefix, String checksum, String authorization) throws Exception {
        String fileId = issuePhotoUploadToken(idempotencyKeyPrefix + "-upload", checksum, 204800, authorization);

        mockMvc.perform(post("/api/v1/app/files/complete")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKeyPrefix + "-complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completeRequest(fileId, checksum, 204800)))
                .andExpect(status().isOk());

        return fileId;
    }

    private String issuePhotoUploadToken(String idempotencyKey, String checksum, long sizeBytes) throws Exception {
        return issuePhotoUploadToken(idempotencyKey, checksum, sizeBytes, "Bearer access_test-token");
    }

    private String issuePhotoUploadToken(
            String idempotencyKey,
            String checksum,
            long sizeBytes,
            String authorization
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/files/upload-token")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileType": "photo",
                                  "mimeType": "image/jpeg",
                                  "sizeBytes": %d,
                                  "checksum": "%s",
                                  "width": 1280,
                                  "height": 960
                                }
                                """.formatted(sizeBytes, checksum)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.fileId");
    }

    private String completeRequest(String fileId, String checksum, long sizeBytes) {
        return """
                {
                  "fileId": "%s",
                  "checksum": "%s",
                  "sizeBytes": %d,
                  "takenAt": "2026-06-04T18:20:00+08:00"
                }
                """.formatted(fileId, checksum, sizeBytes);
    }
}
