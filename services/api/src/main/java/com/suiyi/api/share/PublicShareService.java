package com.suiyi.api.share;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PublicShareService {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");

    public PublicShareResponse getPublicShare(String shareToken) {
        return new PublicShareResponse(
                "active",
                "一段被晚风记住的日子",
                "这一天从一些很小的事情里慢慢亮起来。",
                List.of(Map.of("timeLabel", "傍晚", "text", "和朋友散步，风很舒服。")),
                List.of(),
                "随忆用户",
                OffsetDateTime.now(SERVER_ZONE),
                "https://example.com/download"
        );
    }

    public ShareReportResponse reportPublicShare(
            String shareToken,
            String idempotencyKey,
            ShareReportRequest request
    ) {
        return new ShareReportResponse(
                UUID.randomUUID().toString(),
                "pending",
                OffsetDateTime.now(SERVER_ZONE)
        );
    }
}
