package com.example.demo.controller;

import com.example.demo.audit.AuditLog;
import com.example.demo.common.Result;
import com.example.demo.agent.dto.AgentChatRequest;
import com.example.demo.agent.service.NpuDeploymentAgentService;
import com.example.demo.agent.trace.AgentV1TraceService;
import com.example.demo.agent.vo.AgentChatResponse;
import com.example.demo.dto.AgentConfirmRequest;
import com.example.demo.service.AgentConfirmationService;
import com.example.demo.service.AgentService;
import com.example.demo.vo.AgentPendingConfirmationVO;
import com.example.demo.vo.AgentResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.example.demo.service.ToolLogService;
import com.example.demo.vo.AgentToolLogVO;

import java.util.List;
import org.springframework.web.bind.annotation.*;

/**
 * Agent 接口。
 *
 * 负责接收自然语言问题，并允许 AI 调用后端工具。
 */
@RestController
@RequestMapping("/agent")
public class AgentController {

    private final AgentService agentService;
    private final NpuDeploymentAgentService npuDeploymentAgentService;
    private final AgentV1TraceService agentV1TraceService;
    private final ToolLogService toolLogService;
    private final AgentConfirmationService agentConfirmationService;

    public AgentController(AgentService agentService,
                           NpuDeploymentAgentService npuDeploymentAgentService,
                           AgentV1TraceService agentV1TraceService,
                           ToolLogService toolLogService,
                           AgentConfirmationService agentConfirmationService) {
        this.agentService = agentService;
        this.npuDeploymentAgentService = npuDeploymentAgentService;
        this.agentV1TraceService = agentV1TraceService;
        this.toolLogService = toolLogService;
        this.agentConfirmationService = agentConfirmationService;
    }

    /**
     * Agent 对话接口。
     *
     * POST /agent/chat
     *
     * Body:
     * {
     *   "message": "我上传了哪些文档？"
     * }
     */
    @PostMapping("/chat")
    public Result<AgentChatResponse> chat(@Valid @RequestBody AgentChatRequest requestBody,
                                          HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(npuDeploymentAgentService.chat(currentUserId, requestBody));
    }

    @GetMapping("/traces")
    public Result<List<com.example.demo.agent.vo.AgentTraceVO>> traces(HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(agentV1TraceService.list(currentUserId));
    }

    @GetMapping("/traces/{id}")
    public Result<com.example.demo.agent.vo.AgentTraceVO> traceDetail(@PathVariable("id") Long id,
                                                                      HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(agentV1TraceService.detail(currentUserId, id));
    }


    @GetMapping("/tool-logs")
    public Result<List<AgentToolLogVO>> toolLogs(
            @RequestParam(value = "limit", defaultValue = "20") Integer limit,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        if (limit == null || limit <= 0) {
            limit = 20;
        }

        if (limit > 100) {
            limit = 100;
        }

        return Result.success(toolLogService.listRecentLogVOs(currentUserId, limit));
    }

    /**
     * 查询待确认危险操作列表。
     *
     * GET /agent/confirmations/pending
     */
    @GetMapping("/confirmations/pending")
    public Result<List<AgentPendingConfirmationVO>> pendingConfirmations(HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(agentConfirmationService.listPending(currentUserId));
    }

    /**
     * 确认执行危险操作。
     *
     * POST /agent/confirm
     *
     * Body:
     * {
     *   "confirmToken": "abc123"
     * }
     */
    @PostMapping("/confirm")
    @AuditLog(module = "AGENT_SAFETY", action = "CONFIRM_ACTION")
    public Result<AgentPendingConfirmationVO> confirm(@Valid @RequestBody AgentConfirmRequest requestBody,
                                                       HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        AgentPendingConfirmationVO result = agentConfirmationService.confirmAndExecute(
                requestBody.getConfirmToken(), currentUserId);

        return Result.success(result);
    }

    /**
     * 取消危险操作。
     *
     * POST /agent/confirm/cancel
     *
     * Body:
     * {
     *   "confirmToken": "abc123"
     * }
     */
    @PostMapping("/confirm/cancel")
    @AuditLog(module = "AGENT_SAFETY", action = "CANCEL_ACTION")
    public Result<AgentPendingConfirmationVO> cancel(@Valid @RequestBody AgentConfirmRequest requestBody,
                                                      HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        AgentPendingConfirmationVO result = agentConfirmationService.cancel(
                requestBody.getConfirmToken(), currentUserId);

        return Result.success(result);
    }
}
