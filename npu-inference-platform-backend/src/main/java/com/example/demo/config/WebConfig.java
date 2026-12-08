package com.example.demo.config;

import com.example.demo.interceptor.LoginInterceptor;
import com.example.demo.service.RedisService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;

    public WebConfig(RedisService redisService) {
        this.loginInterceptor = new LoginInterceptor(redisService);
    }

    @Autowired
    public WebConfig(RedisService redisService, ObjectProvider<LoginInterceptor> loginInterceptorProvider) {
        LoginInterceptor resolved = loginInterceptorProvider == null ? null : loginInterceptorProvider.getIfAvailable();
        this.loginInterceptor = resolved != null ? resolved : new LoginInterceptor(redisService);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/auth/register",
                        "/auth/login",
                        "/auth/refresh",
                        "/captcha/**",
                        "/actuator/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs/**"
                );
    }
}
