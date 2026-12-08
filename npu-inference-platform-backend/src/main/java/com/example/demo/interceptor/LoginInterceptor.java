package com.example.demo.interceptor;

import com.example.demo.common.Result;
import com.example.demo.service.RedisService;
import com.example.demo.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

public class LoginInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final RedisService redisService;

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

        String token = authorization;

        if (authorization.startsWith("Bearer ")) {
            token = authorization.substring(7);
        }

        try {
            String blacklistKey = "token:blacklist:" + token;

            if (redisService.exists(blacklistKey)) {
                writeUnauthorized(response, "登录状态已失效，请重新登录");
                return false;
            }

            Claims claims = JwtUtil.parseToken(token);
            Long userId = Long.valueOf(claims.getSubject());
            String role = claims.get("role", String.class);
            try {
                String liveRole = redisService.get("user:role:" + userId);
                if (liveRole != null && !liveRole.isBlank()) {
                    role = liveRole;
                }
            } catch (Exception ignored) {
            }
            if (role == null || role.isBlank()) {
                role = "USER";
            }

            request.setAttribute("currentUserId", userId);
            request.setAttribute("currentUserRole", role.trim().toUpperCase());

            return true;
        } catch (Exception e) {
            writeUnauthorized(response, "登录状态无效或已过期");
            return false;
        }
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");

        String json = objectMapper.writeValueAsString(Result.fail(401, message));

        response.getWriter().write(json);
    }
}
