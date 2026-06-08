package com.suiyi.api.health;

import com.suiyi.api.common.ApiResponse;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");

    @GetMapping("/api/v1/app/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.success(Map.of(
                "status", "UP",
                "service", "suiyi-api",
                "checkedAt", OffsetDateTime.now(SERVER_ZONE)
        ));
    }
}
