package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.Random;

/**
 * 验证码业务类。
 *
 * 必须理解：
 * 1. 生成验证码
 * 2. 存入 Redis
 * 3. 设置过期时间
 * 4. 校验用户提交的验证码
 */
@Service
public class CaptchaService {

    private final RedisService redisService;

    private final Random random = new Random();

    public CaptchaService(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 发送验证码。
     *
     * 这里先不真正发邮件，而是直接返回验证码，方便你测试。
     */
    public String sendEmailCode(String email) {

        if (email == null || email.isBlank()) {
            throw new BusinessException("邮箱不能为空");
        }

        String code = generateCode();

        String key = "captcha:email:" + email;

        /**
         * 把验证码存入 Redis，5 分钟后自动过期。
         */
        redisService.set(key, code, 5 * 60);

        return code;
    }

    /**
     * 校验验证码。
     */
    public void verifyEmailCode(String email, String code) {

        if (email == null || email.isBlank()) {
            throw new BusinessException("邮箱不能为空");
        }

        if (code == null || code.isBlank()) {
            throw new BusinessException("验证码不能为空");
        }

        String key = "captcha:email:" + email;

        String realCode = redisService.get(key);

        if (realCode == null) {
            throw new BusinessException("验证码已过期或不存在");
        }

        if (!realCode.equals(code)) {
            throw new BusinessException("验证码错误");
        }

        /**
         * 验证成功后删除验证码，防止重复使用。
         */
        redisService.delete(key);
    }

    /**
     * 生成 6 位数字验证码。
     */
    private String generateCode() {
        int number = random.nextInt(900000) + 100000;
        return String.valueOf(number);
    }
}