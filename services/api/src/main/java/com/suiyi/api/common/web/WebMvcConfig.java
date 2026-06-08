package com.suiyi.api.common.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AppAuthenticationInterceptor appAuthenticationInterceptor;

    public WebMvcConfig(AppAuthenticationInterceptor appAuthenticationInterceptor) {
        this.appAuthenticationInterceptor = appAuthenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(appAuthenticationInterceptor)
                .addPathPatterns("/api/v1/app/**")
                .excludePathPatterns(
                        "/api/v1/app/auth/**",
                        "/api/v1/app/health",
                        "/api/v1/app/config/**",
                        "/api/v1/app/compliance/**"
                );
    }
}
