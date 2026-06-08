package com.suiyi.api.auth;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.suiyi.api.SuiyiApiApplication;
import com.suiyi.api.common.auth.AccessTokenVerifier;
import com.suiyi.api.common.auth.AuthenticatedUser;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = SuiyiApiApplication.class)
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenVerifier accessTokenVerifier;

    @Test
    void shouldSendSmsCode() throws Exception {
        mockMvc.perform(post("/api/v1/app/auth/sms/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneCountryCode": "+86",
                                  "phone": "13800138000",
                                  "scene": "login",
                                  "deviceId": "device-1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.smsRequestId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.expiresInSeconds", is(300)));
    }

    @Test
    void shouldLoginWithSmsCode() throws Exception {
        String response = mockMvc.perform(post("/api/v1/app/auth/sms/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneCountryCode": "+86",
                                  "phone": "13800138000",
                                  "smsCode": "123456",
                                  "smsRequestId": "sms_req_test",
                                  "deviceId": "device-1",
                                  "agreedPolicyVersion": "2026-06-04"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.userId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.accessToken", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.refreshToken", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.isNewUser", is(true)))
                .andExpect(jsonPath("$.data.profileCompleted", is(false)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String userId = JsonPath.read(response, "$.data.userId");
        String accessToken = JsonPath.read(response, "$.data.accessToken");
        Optional<AuthenticatedUser> authenticatedUser = accessTokenVerifier.verify("Bearer " + accessToken);

        assertTrue(authenticatedUser.isPresent());
        assertEquals(userId, authenticatedUser.get().userId());
    }
}
