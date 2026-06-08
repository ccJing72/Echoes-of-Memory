package com.suiyi.api.auth;

import com.suiyi.api.common.auth.DevUserIds;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final int SMS_EXPIRES_IN_SECONDS = 300;

    public SmsSendResponse sendSmsCode(SmsSendRequest request) {
        return new SmsSendResponse("sms_req_" + UUID.randomUUID(), SMS_EXPIRES_IN_SECONDS);
    }

    public SmsLoginResponse loginWithSmsCode(SmsLoginRequest request) {
        String userKey = "sms-" + UUID.randomUUID().toString().replace("-", "");
        return new SmsLoginResponse(
                DevUserIds.stableUserId(userKey),
                "access_user_" + userKey,
                "refresh_" + UUID.randomUUID(),
                true,
                false
        );
    }
}
