package com.suiyi.api.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.suiyi.api.common.ApiResponse;
import com.suiyi.api.common.auth.AccessTokenVerifier;
import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.auth.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

@Component
public class AppAuthenticationInterceptor implements HandlerInterceptor {

    private final AccessTokenVerifier accessTokenVerifier;
    private final ObjectMapper objectMapper;

    public AppAuthenticationInterceptor(AccessTokenVerifier accessTokenVerifier, ObjectMapper objectMapper) {
        this.accessTokenVerifier = accessTokenVerifier;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) throws IOException {
        if (handler instanceof ResourceHttpRequestHandler) {
            return true;
        }

        Optional<AuthenticatedUser> authenticatedUser = accessTokenVerifier.verify(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (authenticatedUser.isEmpty()) {
            writeUnauthorized(response);
            return false;
        }

        AuthContext.setCurrentUser(authenticatedUser.get());
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception exception
    ) {
        AuthContext.clear();
    }

    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getWriter(),
                ApiResponse.failure("common.unauthorized", "请先登录后再操作")
        );
    }
}
