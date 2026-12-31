package com.backend.user.config;

import com.backend.user.security.UserAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册用户端鉴权拦截器：除注册/登录、后台管理、演示重置外，/api/** 全部要求用户 token。
 */
@Configuration
@RequiredArgsConstructor
public class UserWebConfig implements WebMvcConfigurer {

    private final UserAuthInterceptor userAuthInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(userAuthInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/register",
                        "/api/auth/login",
                        "/api/admin/**",
                        "/api/demo/**")
                .order(1);
    }
}
