package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.ToolRiskLevel;
import com.example.demo.entity.AgentPendingConfirmation;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.AgentPendingConfirmationMapper;
import com.example.demo.vo.AgentPendingConfirmationVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Agent 危险操作确认服务。
 *
 * 负责：
 * 1. 创建待确认记录（PENDING）
 * 2. 确认执行（PENDING → CONFIRMED → 执行工具）
 * 3. 取消操作（PENDING → CANCELED）
 * 4. 过期检测
 */
@Service
public class AgentConfirmationService {

    private static final Logger log = LoggerFactory.getLogger(AgentConfirmationService.class);

    /** 确认令牌有效期（分钟） */
    private static final int EXPIRE_MINUTES = 5;

    private final AgentPendingConfirmationMapper confirmationMapper;
    private final ToolExecutorService toolExecutorService;
    private final AgentTraceService agentTraceService;
    private final ObjectMapper objectMapper;

    public AgentConfirmationService(AgentPendingConfirmationMapper confirmationMapper,
                                     ToolExecutorService toolExecutorService,
                                     AgentTraceService agentTraceService,
                                     ObjectMapper objectMapper) {
        this.confirmationMapper = confirmationMapper;
        this.toolExecutorService = toolExecutorService;
        this.agentTraceService = agentTraceService;
        this.objectMapper = objectMapper;
    }

    /**
     * 创建危险操作待确认记录。
     *
     * @return confirmToken
     */
    public String createPending(Long userId, String traceId, String userMessage,
                                 String toolName, Map<String, Object> arguments,
                                 ToolRiskLevel riskLevel) {
        checkUser(userId);

        String confirmToken = UUID.randomUUID().toString().replace("-", "");

        AgentPendingConfirmation confirmation = new AgentPendingConfirmation();
        confirmation.setConfirmToken(confirmToken);
        confirmation.setUserId(userId);
        confirmation.setTraceId(traceId);
        confirmation.setUserMessage(userMessage);
        confirmation.setToolName(toolName);
        confirmation.setArgumentsJson(toJson(arguments));
        confirmation.setRiskLevel(riskLevel.name());
        confirmation.setStatus("PENDING");
        confirmation.setCreatedTime(LocalDateTime.now());
        confirmation.setExpireTime(LocalDateTime.now().plusMinutes(EXPIRE_MINUTES));

        confirmationMapper.insert(confirmation);

        // 记录 Agent Trace：安全检查步骤
        if (traceId != null && !traceId.isBlank()) {
            agentTraceService.recordStep(userId, traceId, getNextStepOrder(userId, traceId),
                    "SAFETY", "createPendingConfirmation",
                    Map.of("toolName", toolName, "riskLevel", riskLevel.name()),
                    Map.of("confirmToken", confirmToken, "status", "PENDING"),
                    0L, "SUCCESS", null);
        }

        log.info("危险操作待确认已创建，confirmToken={}, toolName={}, riskLevel={}",
                confirmToken, toolName, riskLevel);

        return confirmToken;
    }

    /**
     * 查询当前用户仍有效的 PENDING 危险操作列表（自动将已过期记录置为 EXPIRED）。
     */
    public List<AgentPendingConfirmationVO> listPending(Long userId) {
        checkUser(userId);
        List<AgentPendingConfirmation> rows = confirmationMapper.selectList(
                new LambdaQueryWrapper<AgentPendingConfirmation>()
                        .eq(AgentPendingConfirmation::getUserId, userId)
                        .eq(AgentPendingConfirmation::getStatus, "PENDING")
                        .orderByDesc(AgentPendingConfirmation::getCreatedTime)
                        .last("LIMIT 20")
        );
        LocalDateTime now = LocalDateTime.now();
        List<AgentPendingConfirmationVO> active = new ArrayList<>();
        for (AgentPendingConfirmation row : rows) {
            if (row.getExpireTime() != null && row.getExpireTime().isBefore(now)) {
                row.setStatus("EXPIRED");
                confirmationMapper.updateById(row);
                continue;
            }
            active.add(toVO(row));
        }
        return active;
    }

    /**
     * 确认并执行危险操作。
     *
     * @param confirmToken 确认令牌
     * @param userId 当前用户
     * @return 执行结果
     */
    public AgentPendingConfirmationVO confirmAndExecute(String confirmToken, Long userId) {
        checkUser(userId);

        AgentPendingConfirmation confirmation = getAndValidate(confirmToken, userId);

        if (!"PENDING".equals(confirmation.getStatus())) {
            throw new BusinessException("该操作当前状态为 " + confirmation.getStatus() + "，无法确认执行");
        }

        if (confirmation.getExpireTime() != null
                && confirmation.getExpireTime().isBefore(LocalDateTime.now())) {
            confirmation.setStatus("EXPIRED");
            confirmationMapper.updateById(confirmation);
            throw new BusinessException("确认已过期，请重新发起操作");
        }

        // 标记为已确认
        confirmation.setStatus("CONFIRMED");
        confirmation.setConfirmedTime(LocalDateTime.now());
        confirmationMapper.updateById(confirmation);

        // 解析参数并执行工具
        Map<String, Object> arguments = parseArguments(confirmation.getArgumentsJson());

        try {
            String result = toolExecutorService.execute(userId, confirmation.getToolName(), arguments);

            confirmation.setExecuteResult(result);
            confirmationMapper.updateById(confirmation);

            // 记录 Trace
            if (confirmation.getTraceId() != null && !confirmation.getTraceId().isBlank()) {
                agentTraceService.recordStep(userId, confirmation.getTraceId(),
                        getNextStepOrder(userId, confirmation.getTraceId()),
                        "TOOL", confirmation.getToolName(),
                        arguments, result,
                        0L, "SUCCESS", null);
            }

            log.info("危险操作确认执行成功，confirmToken={}, toolName={}",
                    confirmToken, confirmation.getToolName());

            return toVO(confirmation);

        } catch (Exception e) {
            log.error("危险操作确认执行失败，confirmToken={}, error={}",
                    confirmToken, e.getMessage());

            // 记录 Trace 失败
            if (confirmation.getTraceId() != null && !confirmation.getTraceId().isBlank()) {
                agentTraceService.recordStep(userId, confirmation.getTraceId(),
                        getNextStepOrder(userId, confirmation.getTraceId()),
                        "TOOL", confirmation.getToolName(),
                        arguments, null,
                        0L, "FAILED", e.getMessage());
            }

            throw e;
        }
    }

    /**
     * 取消危险操作。
     *
     * @param confirmToken 确认令牌
     * @param userId 当前用户
     */
    public AgentPendingConfirmationVO cancel(String confirmToken, Long userId) {
        checkUser(userId);

        AgentPendingConfirmation confirmation = getAndValidate(confirmToken, userId);

        if (!"PENDING".equals(confirmation.getStatus())) {
            throw new BusinessException("该操作当前状态为 " + confirmation.getStatus() + "，无法取消");
        }

        confirmation.setStatus("CANCELED");
        confirmation.setConfirmedTime(LocalDateTime.now());
        confirmationMapper.updateById(confirmation);

        log.info("危险操作已取消，confirmToken={}, toolName={}",
                confirmToken, confirmation.getToolName());

        return toVO(confirmation);
    }

    /**
     * 查询确认记录（供前端展示）。
     */
    public AgentPendingConfirmationVO query(String confirmToken, Long userId) {
        checkUser(userId);
        return toVO(getAndValidate(confirmToken, userId));
    }

    /**
     * 获取并校验确认记录。
     */
    private AgentPendingConfirmation getAndValidate(String confirmToken, Long userId) {
        if (confirmToken == null || confirmToken.isBlank()) {
            throw new BusinessException("confirmToken 不能为空");
        }

        LambdaQueryWrapper<AgentPendingConfirmation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentPendingConfirmation::getConfirmToken, confirmToken.trim())
                .eq(AgentPendingConfirmation::getUserId, userId)
                .last("LIMIT 1");

        AgentPendingConfirmation confirmation = confirmationMapper.selectOne(wrapper);
        if (confirmation == null) {
            throw new BusinessException("确认令牌不存在或不属于当前用户");
        }

        return confirmation;
    }

    private Map<String, Object> parseArguments(String argumentsJson) {
        if (argumentsJson == null || argumentsJson.isBlank()) {
            return Map.of();
        }

        try {
            return objectMapper.readValue(argumentsJson,
                    new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("解析待确认记录的参数 JSON 失败，使用空参数: {}", argumentsJson);
            return Map.of();
        }
    }

    private int getNextStepOrder(Long userId, String traceId) {
        // 查询已有步骤数，返回下一步序号
        try {
            java.util.List<com.example.demo.vo.AgentTraceStepVO> steps =
                    agentTraceService.steps(userId, traceId);
            return steps.size() + 1;
        } catch (Exception e) {
            return 1;
        }
    }

    private AgentPendingConfirmationVO toVO(AgentPendingConfirmation entity) {
        return new AgentPendingConfirmationVO(
                entity.getConfirmToken(),
                entity.getToolName(),
                entity.getRiskLevel(),
                entity.getStatus(),
                entity.getUserMessage(),
                entity.getCreatedTime(),
                entity.getExpireTime(),
                entity.getExecuteResult()
        );
    }

    private String toJson(Object obj) {
        try {
            if (obj == null) {
                return "{}";
            }
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }
}
