package com.suiyi.api.auth;

import com.suiyi.api.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/v1/app/auth/sms/send")
    public ApiResponse<SmsSendResponse> sendSmsCode(@Valid @RequestBody SmsSendRequest request) {
        return ApiResponse.success(authService.sendSmsCode(request));
    }

    @PostMapping("/api/v1/app/auth/sms/login")
    public ApiResponse<SmsLoginResponse> loginWithSmsCode(@Valid @RequestBody SmsLoginRequest request) {
        return ApiResponse.success(authService.loginWithSmsCode(request));
    }
}

record SmsSendRequest(
        @NotBlank String phoneCountryCode,
        @NotBlank String phone,
        @NotBlank String scene,
        @NotBlank String deviceId
) {
}

record SmsSendResponse(
        String smsRequestId,
        int expiresInSeconds
) {
}

record SmsLoginRequest(
        @NotBlank String phoneCountryCode,
        @NotBlank String phone,
        @NotBlank String smsCode,
        @NotBlank String smsRequestId,
        @NotBlank String deviceId,
        @NotBlank String agreedPolicyVersion
) {
}

record SmsLoginResponse(
        String userId,
        String accessToken,
        String refreshToken,
        boolean isNewUser,
        boolean profileCompleted
) {
}
