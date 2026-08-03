package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.AgentTraceService;
import com.example.demo.vo.AgentTraceDetailVO;
import com.example.demo.vo.AgentTraceStepVO;
import com.example.demo.vo.AgentTraceVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/agent-traces")
public class AgentTraceController {

    private final AgentTraceService agentTraceService;

    public AgentTraceController(AgentTraceService agentTraceService) {
        this.agentTraceService = agentTraceService;
    }

    @GetMapping
    public Result<List<AgentTraceVO>> list(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "limit", required = false, defaultValue = "20") Integer limit,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(agentTraceService.list(currentUserId, status, limit));
    }

    @GetMapping("/{traceId}")
    public Result<AgentTraceDetailVO> detail(@PathVariable("traceId") String traceId,
                                             HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(agentTraceService.detail(currentUserId, traceId));
    }

    @GetMapping("/{traceId}/steps")
    public Result<List<AgentTraceStepVO>> steps(@PathVariable("traceId") String traceId,
                                                HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(agentTraceService.steps(currentUserId, traceId));
    }
}
