package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.UnifiedTaskService;
import com.example.demo.vo.TaskStatusLogVO;
import com.example.demo.vo.UnifiedTaskDetailVO;
import com.example.demo.vo.UnifiedTaskVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/tasks")
public class UnifiedTaskController {

    private final UnifiedTaskService unifiedTaskService;

    public UnifiedTaskController(UnifiedTaskService unifiedTaskService) {
        this.unifiedTaskService = unifiedTaskService;
    }

    @GetMapping
    public Result<List<UnifiedTaskVO>> list(
            @RequestParam(value = "taskType", required = false) String taskType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "limit", required = false, defaultValue = "20") Integer limit,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(unifiedTaskService.list(currentUserId, taskType, status, limit));
    }

    @GetMapping("/{taskType}/{taskId}")
    public Result<UnifiedTaskDetailVO> detail(@PathVariable("taskType") String taskType,
                                              @PathVariable("taskId") Long taskId,
                                              HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(unifiedTaskService.detail(currentUserId, taskType, taskId));
    }

    @GetMapping("/{taskType}/{taskId}/status-logs")
    public Result<List<TaskStatusLogVO>> statusLogs(@PathVariable("taskType") String taskType,
                                                    @PathVariable("taskId") Long taskId,
                                                    HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(unifiedTaskService.statusLogs(currentUserId, taskType, taskId));
    }
}
