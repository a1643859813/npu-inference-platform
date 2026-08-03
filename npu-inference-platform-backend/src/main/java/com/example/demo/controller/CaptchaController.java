package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.CaptchaService;
import com.example.demo.service.RateLimitService;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/captcha")
public class CaptchaController {
    private final CaptchaService captchaService;
    private final RateLimitService rateLimitService;


    public CaptchaController(CaptchaService captchaService, RateLimitService rateLimitService) {
        this.captchaService = captchaService;
        this.rateLimitService = rateLimitService;
    }


    @PostMapping("/send")
    public Result<String> send(
            @RequestParam("email") String email,
            HttpServletRequest request) {

        String ip = getClientIp(request);

        String rateLimitKey = "rate:captcha:send:" + ip;

        /**
         * 同一个 IP 60 秒内最多请求 10 次。
         */
        rateLimitService.checkRateLimit(rateLimitKey, 10, 60);

        String code = captchaService.sendEmailCode(email);

        return Result.success(code);
    }
        @PostMapping("/verify")
        public Result<Void> verify(
                @RequestParam("email") String email,
                @RequestParam("code") String code) {

            captchaService.verifyEmailCode(email, code);
               return Result.success();

        }
    private String getClientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}