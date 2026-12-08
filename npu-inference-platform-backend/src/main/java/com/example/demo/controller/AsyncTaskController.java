package com.example.demo.controller;

import com.example.demo.audit.AuditLog;
import com.example.demo.common.Result;
import com.example.demo.dto.CreateModelConversionTaskRequest;
import com.example.demo.mq.AsyncTaskDispatcherService;
import com.example.demo.mq.AsyncTaskDlqService;
import com.example.demo.mq.AsyncTaskReceiptVO;
import com.example.demo.mq.TaskDeadLetter;
import com.example.demo.ratelimit.RateLimit;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Asynchronous RabbitMQ-backed task submission endpoints protected by Redis Lua @RateLimit
 * and Redis SETNX idempotency.
 */
@RestController
@RequestMapping("/async-tasks")
public class AsyncTaskController {

    private final AsyncTaskDispatcherService asyncTaskDispatcherService;
    private final AsyncTaskDlqService asyncTaskDlqService;

    public AsyncTaskController(AsyncTaskDispatcherService asyncTaskDispatcherService) {
        this(asyncTaskDispatcherService, (AsyncTaskDlqService) null);
    }

    @Autowired
    public AsyncTaskController(AsyncTaskDispatcherService asyncTaskDispatcherService,
                               ObjectProvider<AsyncTaskDlqService> dlqServiceProvider) {
        this(asyncTaskDispatcherService, dlqServiceProvider == null ? null : dlqServiceProvider.getIfAvailable());
    }

    public AsyncTaskController(AsyncTaskDispatcherService asyncTaskDispatcherService,
                               AsyncTaskDlqService asyncTaskDlqService) {
        this.asyncTaskDispatcherService = asyncTaskDispatcherService;
        this.asyncTaskDlqService = asyncTaskDlqService;
    }

    @PostMapping(value = "/inferences", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimit(prefix = "async:infer", maxCount = 20, windowSeconds = 60, message = "异步推理提交过于频繁，请稍后再试")
    public Result<AsyncTaskReceiptVO> submitInference(
            @RequestParam("modelVersionId") Long modelVersionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "runtimeMode", required = false) String runtimeMode,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(asyncTaskDispatcherService.submitInference(
                userId,
                modelVersionId,
                file,
                runtimeMode,
                idempotencyKey
        ));
    }

    @PostMapping("/conversions")
    @RateLimit(prefix = "async:convert", maxCount = 10, windowSeconds = 60, message = "异步转换提交过于频繁，请稍后再试")
    public Result<AsyncTaskReceiptVO> submitConversion(
            @Valid @RequestBody CreateModelConversionTaskRequest body,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(asyncTaskDispatcherService.submitConversion(
                userId,
                body,
                idempotencyKey
        ));
    }

    @GetMapping("/dlq")
    public Result<java.util.List<TaskDeadLetter>> listDeadLetters(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(asyncTaskDlqService.listByUser(userId));
    }

    @PostMapping("/dlq/{id}/replay")
    @AuditLog(module = "ASYNC_DLQ", action = "REPLAY_DLQ")
    @RateLimit(prefix = "async:dlq:replay", maxCount = 10, windowSeconds = 60, message = "死信重放过于频繁，请稍后再试")
    public Result<AsyncTaskReceiptVO> replayDeadLetter(@PathVariable("id") Long id,
                                                       HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return Result.success(asyncTaskDlqService.replay(userId, id));
    }
}
