package com.example.demo.interceptor;

import com.example.demo.common.Result;
import com.example.demo.service.RedisService;
import com.example.demo.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final long L1_TTL_MILLIS = 3_000L;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RedisService redisService;
    private final Cache<String, CachedPrincipal> l1PrincipalCache = Caffeine.newBuilder()
            .maximumSize(20_000)
            .expireAfterWrite(L1_TTL_MILLIS, TimeUnit.MILLISECONDS)
            .build();

    public LoginInterceptor(RedisService redisService) {
        this.redisService = redisService;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) throws Exception {

        String authorization = request.getHeader("Authorization");

        if (authorization == null || authorization.isBlank()) {
            writeUnauthorized(response, "请先登录");
            return false;
        }

        String token = authorization.startsWith("Bearer ")
                ? authorization.substring(7)
                : authorization;

        long now = System.currentTimeMillis();
        CachedPrincipal cached = l1PrincipalCache.getIfPresent(token);
        if (cached != null) {
            if (now < cached.expireAtMillis()) {
                request.setAttribute("currentUserId", cached.userId());
                request.setAttribute("currentUserRole", cached.role());
                return true;
            }
            l1PrincipalCache.invalidate(token);
        }

        try {
            Claims claims = JwtUtil.parseToken(token);
            Long userId = Long.valueOf(claims.getSubject());
            String role = claims.get("role", String.class);

            String blacklistKey = "token:blacklist:" + token;
            String liveRoleKey = "user:role:" + userId;
            boolean blacklisted;
            String liveRole = null;

            List<String> batched = null;
            try {
                batched = redisService.multiGet(List.of(blacklistKey, liveRoleKey));
            } catch (Exception ignored) {
            }

            if (batched != null && batched.size() >= 2) {
                blacklisted = batched.get(0) != null;
                liveRole = batched.get(1);
            } else {
                blacklisted = redisService.exists(blacklistKey);
                try {
                    liveRole = redisService.get(liveRoleKey);
                } catch (Exception ignored) {
                }
            }

            if (blacklisted) {
                writeUnauthorized(response, "登录状态已失效，请重新登录");
                return false;
            }

            if (liveRole != null && !liveRole.isBlank()) {
                role = liveRole;
            }
            String normalizedRole = (role == null || role.isBlank())
                    ? "USER"
                    : role.trim().toUpperCase();

            long jwtExpireAt = claims.getExpiration() != null
                    ? claims.getExpiration().getTime()
                    : now + L1_TTL_MILLIS;
            long l1ExpireAt = Math.min(now + L1_TTL_MILLIS, jwtExpireAt);
            if (l1ExpireAt > now) {
                l1PrincipalCache.put(token, new CachedPrincipal(userId, normalizedRole, l1ExpireAt));
            }

            request.setAttribute("currentUserId", userId);
            request.setAttribute("currentUserRole", normalizedRole);
            return true;
        } catch (Exception e) {
            writeUnauthorized(response, "登录状态无效或已过期");
            return false;
        }
    }

    public void evictToken(String token) {
        if (token != null && !token.isBlank()) {
            l1PrincipalCache.invalidate(token);
        }
    }

    public void evictUser(Long userId) {
        if (userId == null) {
            return;
        }
        l1PrincipalCache.asMap().entrySet().removeIf(entry -> userId.equals(entry.getValue().userId()));
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");

        String json = objectMapper.writeValueAsString(Result.fail(401, message));

        response.getWriter().write(json);
    }

    private record CachedPrincipal(Long userId, String role, long expireAtMillis) {
    }
}
