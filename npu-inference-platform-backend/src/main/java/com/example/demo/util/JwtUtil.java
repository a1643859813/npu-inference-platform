package com.example.demo.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

public class JwtUtil {
    private static final String DEFAULT_SECRET = "12345678901234567890123456789012";

    private static final long EXPIRE_TIME = 2 * 60 * 60 * 1000L;

    private static final SecretKey SECRET_KEY = initSecretKey();

    private static final JwtParser JWT_PARSER = Jwts.parser()
            .verifyWith(SECRET_KEY)
            .build();

    private static SecretKey initSecretKey() {
        String envSecret = System.getenv("JWT_SECRET");
        String resolved = (envSecret != null && envSecret.getBytes(StandardCharsets.UTF_8).length >= 32)
                ? envSecret
                : DEFAULT_SECRET;
        return Keys.hmacShaKeyFor(resolved.getBytes(StandardCharsets.UTF_8));
    }

    public static String generateToken(Long userId, String name) {
        return generateToken(userId, name, "USER");
    }

    public static String generateToken(Long userId, String name, String role) {
        String normalizedRole = (role == null || role.isBlank()) ? "USER" : role.trim().toUpperCase();
        Date now = new Date();
        Date expireTime = new Date(now.getTime() + EXPIRE_TIME);
        return Jwts.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .subject(String.valueOf(userId))
                .claim("name", name)
                .claim("role", normalizedRole)
                .issuedAt(now)
                .expiration(expireTime)
                .signWith(SECRET_KEY)
                .compact();
    }

    public static Claims parseToken(String token) {
        return JWT_PARSER
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从 token 中获取用户 id。
     */
    public static Long getUserId(String token) {
        Claims claims = parseToken(token);
        return Long.valueOf(claims.getSubject());
    }
    /**
     * 获取 token 剩余有效时间，单位：秒。
     *
     * 用途：
     * 用户退出登录后，把 token 放进 Redis 黑名单。
     * 黑名单的过期时间应该和 token 剩余时间一致。
     */
    public static long getRemainingSeconds(String token) {
        Claims claims = parseToken(token);

        long expireTime = claims.getExpiration().getTime();
        long now = System.currentTimeMillis();

        long remainingMillis = expireTime - now;

        if (remainingMillis <= 0) {
            return 0;
        }

        return remainingMillis / 1000;
    }
}
