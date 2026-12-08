package com.example.demo.ratelimit;

import com.example.demo.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * AOP aspect enforcing {@link RateLimit} annotations via {@link RateLimitService}.
 */
@Aspect
@Component
public class RateLimitAspect {

    private final RateLimitService rateLimitService;

    public RateLimitAspect(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @Before("@annotation(rateLimit)")
    public void enforceRateLimit(RateLimit rateLimit) {
        String subject = resolveSubject();
        String key = "ratelimit:" + rateLimit.prefix() + ":" + subject;
        rateLimitService.checkRateLimit(
                key,
                rateLimit.maxCount(),
                rateLimit.windowSeconds(),
                rateLimit.message()
        );
    }

    private String resolveSubject() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "system";
        }
        HttpServletRequest request = attrs.getRequest();
        Object userId = request.getAttribute("currentUserId");
        if (userId != null) {
            return "user-" + userId;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }
        return request.getRemoteAddr() == null ? "anonymous" : request.getRemoteAddr();
    }
}
