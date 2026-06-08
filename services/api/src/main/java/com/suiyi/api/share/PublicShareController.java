package com.suiyi.api.share;

import com.suiyi.api.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicShareController {

    private final PublicShareService publicShareService;

    public PublicShareController(PublicShareService publicShareService) {
        this.publicShareService = publicShareService;
    }

    @GetMapping("/api/v1/web/shares/{shareToken}")
    public ApiResponse<PublicShareResponse> getPublicShare(@PathVariable String shareToken) {
        return ApiResponse.success(publicShareService.getPublicShare(shareToken));
    }

    @PostMapping("/api/v1/web/shares/{shareToken}/reports")
    public ApiResponse<ShareReportResponse> reportPublicShare(
            @PathVariable String shareToken,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ShareReportRequest request
    ) {
        return ApiResponse.success(publicShareService.reportPublicShare(shareToken, idempotencyKey, request));
    }
}

record PublicShareResponse(
        String status,
        String memoryTitle,
        String content,
        List<Map<String, String>> timeline,
        List<Map<String, String>> publicFiles,
        String nickname,
        OffsetDateTime generatedAt,
        String downloadAppUrl
) {
}

record ShareReportRequest(
        @NotBlank String reason,
        String description,
        String contact,
        @NotBlank String visitorDeviceId
) {
}

record ShareReportResponse(
        String reportId,
        String status,
        OffsetDateTime createdAt
) {
}
