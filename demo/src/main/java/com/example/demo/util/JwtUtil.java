package com.example.demo.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

public class JwtUtil {
    private static final String SECRET = "12345678901234567890123456789012";

    private static final long EXPIRE_TIME =2*60*60*1000L;
    private static SecretKey getSecretKey() {
        return Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    public static String generateToken(Long userId,String name) {
        Date now = new Date();
        Date expireTime = new Date(now.getTime() + EXPIRE_TIME);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("name",name)
                .issuedAt(now)
                .expiration(expireTime)
                .signWith(getSecretKey())
                .compact();
    }
    public static Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getSecretKey())
                .build()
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
