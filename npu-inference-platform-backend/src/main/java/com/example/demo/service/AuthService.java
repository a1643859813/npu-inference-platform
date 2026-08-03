package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.dto.LoginRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.User;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.UserMapper;
import com.example.demo.util.JwtUtil;
import com.example.demo.vo.LoginResponse;
import com.example.demo.vo.UserProfileVO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserMapper userMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private final RedisService redisService;

    public AuthService(UserMapper userMapper, RedisService redisService) {
        this.userMapper = userMapper;
        this.redisService = redisService;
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

        String token = JwtUtil.generateToken(user.getId(), user.getName());

        return new LoginResponse(token, user.getId(), user.getName());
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

        long remainingSeconds = JwtUtil.getRemainingSeconds(token);

        if (remainingSeconds <= 0) {
            return;
        }

        String blacklistKey = "token:blacklist:" + token;

        redisService.set(blacklistKey, "logout", remainingSeconds);
    }

    private User findByName(String name) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getName, name);

        return userMapper.selectOne(wrapper);
    }
}
