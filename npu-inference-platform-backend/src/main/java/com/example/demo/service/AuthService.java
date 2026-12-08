package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.ErrorCode;
import com.example.demo.dto.LoginRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.User;
import com.example.demo.exception.BusinessException;
import com.example.demo.interceptor.LoginInterceptor;
import com.example.demo.mapper.UserMapper;
import com.example.demo.util.JwtUtil;
import com.example.demo.vo.LoginResponse;
import com.example.demo.vo.UserProfileVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthService {

    private static final long REFRESH_TOKEN_TTL_SECONDS = 7L * 24 * 3600;
    private static final String REFRESH_TOKEN_PREFIX = "auth:refresh:";
    private static final String USER_REFRESH_PREFIX = "auth:user-refresh:";

    private final UserMapper userMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private final RedisService redisService;

    private LoginInterceptor loginInterceptor;

    public AuthService(UserMapper userMapper, RedisService redisService) {
        this.userMapper = userMapper;
        this.redisService = redisService;
    }

    @Autowired(required = false)
    public void setLoginInterceptor(LoginInterceptor loginInterceptor) {
        this.loginInterceptor = loginInterceptor;
    }

    public User register(RegisterRequest request) {
        User existUser = findByName(request.getName());

        if (existUser != null) {
            throw new BusinessException("用户名已存在");
        }

        User user = new User();
        user.setName(request.getName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setRole("USER");

        userMapper.insert(user);

        user.setPassword(null);

        return user;
    }

    public LoginResponse login(LoginRequest request) {
        User user = findByName(request.getName());

        if (user == null) {
            throw new BusinessException("用户名或密码错误");
        }

        boolean matched = passwordEncoder.matches(
                request.getPassword(),
                user.getPassword()
        );

        if (!matched) {
            throw new BusinessException("用户名或密码错误");
        }

        String token = JwtUtil.generateToken(user.getId(), user.getName(), user.getRole());
        String refreshToken = issueRefreshToken(user.getId(), null);

        return new LoginResponse(token, refreshToken, user.getId(), user.getName(), user.getRole());
    }

    public LoginResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "refreshToken 不能为空");
        }
        String trimmed = refreshToken.trim();
        String uidStr = redisService.get(REFRESH_TOKEN_PREFIX + trimmed);
        if (uidStr == null || uidStr.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "刷新令牌已过期或已注销，请重新登录");
        }
        Long userId = Long.valueOf(uidStr.trim());
        User user = userMapper.selectById(userId);
        if (user == null) {
            redisService.delete(REFRESH_TOKEN_PREFIX + trimmed);
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户不存在，请重新登录");
        }
        String role = (user.getRole() == null || user.getRole().isBlank())
                ? "USER"
                : user.getRole().trim().toUpperCase();
        String newAccessToken = JwtUtil.generateToken(user.getId(), user.getName(), role);
        String newRefreshToken = issueRefreshToken(user.getId(), trimmed);
        return new LoginResponse(newAccessToken, newRefreshToken, user.getId(), user.getName(), role);
    }

    public UserProfileVO getCurrentUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        String cacheKey = "user:profile:" + userId;
        UserProfileVO cachedUser = redisService.getObject(cacheKey, UserProfileVO.class);

        if (cachedUser != null) {
            return cachedUser;
        }

        User user = userMapper.selectById(userId);

        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        UserProfileVO userProfile = new UserProfileVO(
                user.getId(),
                user.getName(),
                user.getRole(),
                user.getEmail()
        );

        redisService.setObject(cacheKey, userProfile, 30 * 60);

        return userProfile;
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException("token 不能为空");
        }

        if (loginInterceptor != null) {
            loginInterceptor.evictToken(token);
        }

        try {
            Long userId = JwtUtil.getUserId(token);
            String rt = redisService.get(USER_REFRESH_PREFIX + userId);
            if (rt != null && !rt.isBlank()) {
                redisService.delete(REFRESH_TOKEN_PREFIX + rt.trim());
                redisService.delete(USER_REFRESH_PREFIX + userId);
            }
        } catch (Exception ignored) {
        }

        long remainingSeconds = JwtUtil.getRemainingSeconds(token);

        if (remainingSeconds <= 0) {
            return;
        }

        String blacklistKey = "token:blacklist:" + token;

        redisService.set(blacklistKey, "logout", remainingSeconds);
    }

    private String issueRefreshToken(Long userId, String oldRefreshToken) {
        if (oldRefreshToken != null && !oldRefreshToken.isBlank()) {
            redisService.delete(REFRESH_TOKEN_PREFIX + oldRefreshToken);
        }
        String previousForUser = redisService.get(USER_REFRESH_PREFIX + userId);
        if (previousForUser != null && !previousForUser.isBlank()) {
            redisService.delete(REFRESH_TOKEN_PREFIX + previousForUser.trim());
        }
        String rt = UUID.randomUUID().toString().replace("-", "");
        redisService.set(REFRESH_TOKEN_PREFIX + rt, String.valueOf(userId), REFRESH_TOKEN_TTL_SECONDS);
        redisService.set(USER_REFRESH_PREFIX + userId, rt, REFRESH_TOKEN_TTL_SECONDS);
        return rt;
    }

    private User findByName(String name) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getName, name);

        return userMapper.selectOne(wrapper);
    }
}
