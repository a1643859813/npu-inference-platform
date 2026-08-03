package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.entity.AgentToolLog;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.AgentToolLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import com.example.demo.vo.AgentToolLogVO;

import java.util.stream.Collectors;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Agent 工具调用日志服务。
 *
 * 负责：
 * 1. 记录工具调用成功日志
 * 2. 记录工具调用失败日志
 * 3. 查询当前用户工具调用日志
 */
@Service
public class ToolLogService {

    private final AgentToolLogMapper agentToolLogMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public ToolLogService(AgentToolLogMapper agentToolLogMapper) {
        this.agentToolLogMapper = agentToolLogMapper;
    }

    /**
     * 记录工具调用成功日志。
     */
    public void logSuccess(Long userId,
                           String userMessage,
                           String toolName,
                           Object arguments,
                           String toolResult) {

        AgentToolLog log = new AgentToolLog();
        log.setUserId(userId);
        log.setUserMessage(userMessage);
        log.setToolName(toolName);
        log.setArgumentsJson(toJson(arguments));
        log.setToolResult(toolResult);
        log.setSuccess(1);
        log.setErrorMessage(null);
        log.setCreatedTime(LocalDateTime.now());

        agentToolLogMapper.insert(log);
    }

    /**
     * 记录工具调用失败日志。
     */
    public void logFailure(Long userId,
                           String userMessage,
                           String toolName,
                           Object arguments,
                           String errorMessage) {

        AgentToolLog log = new AgentToolLog();
        log.setUserId(userId);
        log.setUserMessage(userMessage);
        log.setToolName(toolName);
        log.setArgumentsJson(toJson(arguments));
        log.setToolResult(null);
        log.setSuccess(0);
        log.setErrorMessage(errorMessage);
        log.setCreatedTime(LocalDateTime.now());

        agentToolLogMapper.insert(log);
    }

    /**
     * 查询当前用户最近的工具调用日志。
     */
    public List<AgentToolLog> listRecentLogs(Long userId, int limit) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        LambdaQueryWrapper<AgentToolLog> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(AgentToolLog::getUserId, userId)
                .orderByDesc(AgentToolLog::getCreatedTime)
                .last("LIMIT " + limit);

        return agentToolLogMapper.selectList(wrapper);
    }
    /**
     * 查询当前用户最近工具调用日志，返回 VO。
     */
    public List<AgentToolLogVO> listRecentLogVOs(Long userId, int limit) {

        List<AgentToolLog> logs = listRecentLogs(userId, limit);

        return logs.stream()
                .map(log -> new AgentToolLogVO(
                        log.getId(),
                        log.getUserMessage(),
                        log.getToolName(),
                        log.getArgumentsJson(),
                        log.getToolResult(),
                        log.getSuccess(),
                        log.getErrorMessage(),
                        log.getCreatedTime()
                ))
                .collect(Collectors.toList());
    }
    /**
     * 转 JSON。
     */
    private String toJson(Object object) {
        try {
            if (object == null) {
                return "{}";
            }

            return objectMapper.writeValueAsString(object);
        } catch (Exception e) {
            return "{}";
        }
    }
}