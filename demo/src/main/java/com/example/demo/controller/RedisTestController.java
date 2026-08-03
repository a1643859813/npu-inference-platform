package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.RedisService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/redis")
public class RedisTestController {

    private final RedisService redisService;

    public RedisTestController(RedisService redisService) {
        this.redisService = redisService;
    }

    /**
     * 存数据。
     *
     * 示例：
     * POST /redis/set?key=name&value=zhangsan
     */
    @PostMapping("/set")
    public Result<Void> set(
            @RequestParam("key") String key,
            @RequestParam("value") String value) {

        redisService.set(key, value);
        return Result.success();
    }

    /**
     * 存数据，并设置过期时间。
     *
     * 示例：
     * POST /redis/set-expire?key=code&value=123456&seconds=60
     */
    @PostMapping("/set-expire")
    public Result<Void> setWithExpire(
            @RequestParam("key") String key,
            @RequestParam("value") String value,
            @RequestParam("seconds") Long seconds) {

        redisService.set(key, value, seconds);
        return Result.success();
    }

    /**
     * 取数据。
     *
     * 示例：
     * GET /redis/get?key=name
     */
    @GetMapping("/get")
    public Result<String> get(@RequestParam("key") String key) {
        return Result.success(redisService.get(key));
    }

    /**
     * 删除数据。
     *
     * 示例：
     * DELETE /redis/delete?key=name
     */
    @DeleteMapping("/delete")
    public Result<Void> delete(@RequestParam("key") String key) {
        redisService.delete(key);
        return Result.success();
    }
}