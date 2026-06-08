package com.suiyi.worker.health;

import com.suiyi.worker.common.WorkerResponse;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WorkerHealthController {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");

    @GetMapping("/internal/v1/worker/health")
    public WorkerResponse<Map<String, Object>> health() {
        return WorkerResponse.success(Map.of(
                "status", "UP",
                "service", "suiyi-worker",
                "checkedAt", OffsetDateTime.now(SERVER_ZONE)
        ));
    }
}
