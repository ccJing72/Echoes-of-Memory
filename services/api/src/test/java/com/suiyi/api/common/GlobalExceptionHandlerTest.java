package com.suiyi.api.common;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.suiyi.api.SuiyiApiApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = SuiyiApiApplication.class)
@AutoConfigureMockMvc
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnUnifiedErrorResponseForUnknownPath() throws Exception {
        mockMvc.perform(get("/api/v1/app/not-exists"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")))
                .andExpect(jsonPath("$.error.message").exists())
                .andExpect(jsonPath("$.meta.requestId").exists())
                .andExpect(jsonPath("$.meta.serverTime").exists());
    }

    @Test
    void shouldReturnUnifiedErrorResponseForMissingIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "今天傍晚的风很舒服。",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldReturnUnauthorizedForMissingAccessToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Idempotency-Key", "record-create-unauthorized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "今天傍晚的风很舒服。",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.unauthorized")));
    }

    @Test
    void shouldReturnUnauthorizedForMalformedAccessToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Basic test-token")
                        .header("Idempotency-Key", "record-create-unauthorized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "今天傍晚的风很舒服。",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.unauthorized")));
    }

    @Test
    void shouldReturnUnauthorizedForInvalidAccessToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer invalid-token")
                        .header("Idempotency-Key", "record-create-unauthorized")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "今天傍晚的风很舒服。",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.unauthorized")));
    }

    @Test
    void shouldReturnUnauthorizedForUnsafeTestUserAccessToken() throws Exception {
        mockMvc.perform(post("/api/v1/app/records")
                        .header("Authorization", "Bearer access_user_../private")
                        .header("Idempotency-Key", "record-create-unsafe-user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "text",
                                  "textContent": "今天傍晚的风很舒服。",
                                  "occurredAt": "2026-06-04T18:30:00+08:00"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.unauthorized")));
    }
}
