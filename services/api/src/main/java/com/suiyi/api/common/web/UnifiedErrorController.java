package com.suiyi.api.common.web;

import com.suiyi.api.common.ApiResponse;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UnifiedErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<ApiResponse<Void>> handleError(HttpServletRequest request) {
        HttpStatus status = resolveStatus(request);
        String code = switch (status) {
            case BAD_REQUEST -> "common.invalid_request";
            case UNAUTHORIZED -> "common.unauthorized";
            case FORBIDDEN -> "common.forbidden";
            case NOT_FOUND -> "common.not_found";
            case CONFLICT -> "common.conflict";
            case TOO_MANY_REQUESTS -> "common.rate_limited";
            default -> "common.internal_error";
        };
        String message = status == HttpStatus.NOT_FOUND ? "资源不存在或已删除" : "请求处理失败";
        return ResponseEntity.status(status).body(ApiResponse.failure(code, message));
    }

    private HttpStatus resolveStatus(HttpServletRequest request) {
        Object statusCode = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (statusCode instanceof Integer code) {
            return HttpStatus.resolve(code) == null ? HttpStatus.INTERNAL_SERVER_ERROR : HttpStatus.valueOf(code);
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
