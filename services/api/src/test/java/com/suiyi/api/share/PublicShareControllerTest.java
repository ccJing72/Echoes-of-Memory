package com.suiyi.api.share;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class PublicShareControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnPublicShareByToken() throws Exception {
        mockMvc.perform(get("/api/v1/web/shares/demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("active")))
                .andExpect(jsonPath("$.data.memoryTitle", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.nickname", not(blankOrNullString())));
    }

    @Test
    void shouldSubmitShareReport() throws Exception {
        mockMvc.perform(post("/api/v1/web/shares/demo-token/reports")
                        .header("Idempotency-Key", "report-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reason": "privacy",
                                  "description": "疑似泄露隐私",
                                  "contact": "user@example.com",
                                  "visitorDeviceId": "visitor-1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.reportId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.status", is("pending")))
                .andExpect(jsonPath("$.data.createdAt", not(blankOrNullString())));
    }
}
