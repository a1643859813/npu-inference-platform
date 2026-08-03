package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.entity.AgentTrace;
import com.example.demo.entity.AgentTraceStep;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.AgentTraceMapper;
import com.example.demo.mapper.AgentTraceStepMapper;
import com.example.demo.vo.AgentTraceDetailVO;
import com.example.demo.vo.AgentTraceStepVO;
import com.example.demo.vo.AgentTraceVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AgentTraceService {

    private static final int MAX_TEXT_LENGTH = 8000;
    private static final int SUMMARY_LENGTH = 200;

    private final AgentTraceMapper agentTraceMapper;
    private final AgentTraceStepMapper agentTraceStepMapper;
    private final ObjectMapper objectMapper;

    public AgentTraceService(AgentTraceMapper agentTraceMapper,
                             AgentTraceStepMapper agentTraceStepMapper,
                             ObjectMapper objectMapper) {
        this.agentTraceMapper = agentTraceMapper;
        this.agentTraceStepMapper = agentTraceStepMapper;
        this.objectMapper = objectMapper;
    }

    public String startTrace(Long userId, String userQuestion) {
        checkUser(userId);

        String traceId = UUID.randomUUID().toString().replace("-", "");
        AgentTrace trace = new AgentTrace();
        trace.setTraceId(traceId);
        trace.setUserId(userId);
        trace.setUserQuestion(truncate(userQuestion));
        trace.setStatus("RUNNING");
        trace.setCreatedTime(LocalDateTime.now());
        agentTraceMapper.insert(trace);
        return traceId;
    }

    public void recordStep(Long userId, String traceId, int stepOrder, String stepType,
                           String stepName, Object input, Object output, long latencyMs,
                           String status, String errorMessage) {
        if (traceId == null || traceId.isBlank()) {
            return;
        }

        AgentTraceStep step = new AgentTraceStep();
        step.setTraceId(traceId);
        step.setUserId(userId);
        step.setStepOrder(stepOrder);
        step.setStepType(stepType);
        step.setStepName(stepName);
        step.setInputJson(toJson(input));
        step.setOutputJson(toJson(output));
        step.setLatencyMs(latencyMs);
        step.setStatus(status);
        step.setErrorMessage(truncate(errorMessage));
        step.setCreatedTime(LocalDateTime.now());
        agentTraceStepMapper.insert(step);
    }

    public void finishSuccess(Long userId, String traceId, String finalAnswer, long totalLatencyMs) {
        finish(userId, traceId, "SUCCESS", finalAnswer, null, totalLatencyMs);
    }

    public void finishFailed(Long userId, String traceId, String errorMessage, long totalLatencyMs) {
        finish(userId, traceId, "FAILED", null, errorMessage, totalLatencyMs);
    }

    public List<AgentTraceVO> list(Long userId, String status, Integer limit) {
        checkUser(userId);

        LambdaQueryWrapper<AgentTrace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentTrace::getUserId, userId);

        if (status != null && !status.isBlank()) {
            wrapper.eq(AgentTrace::getStatus, normalizeStatus(status));
        }

        wrapper.orderByDesc(AgentTrace::getCreatedTime)
                .last("LIMIT " + normalizeLimit(limit));

        return agentTraceMapper.selectList(wrapper)
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    public AgentTraceDetailVO detail(Long userId, String traceId) {
        AgentTrace trace = getTraceAndCheckOwner(userId, traceId);
        return new AgentTraceDetailVO(toVO(trace), steps(userId, traceId));
    }

    public List<AgentTraceStepVO> steps(Long userId, String traceId) {
        getTraceAndCheckOwner(userId, traceId);

        LambdaQueryWrapper<AgentTraceStep> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentTraceStep::getUserId, userId)
                .eq(AgentTraceStep::getTraceId, traceId)
                .orderByAsc(AgentTraceStep::getStepOrder)
                .orderByAsc(AgentTraceStep::getId);

        return agentTraceStepMapper.selectList(wrapper)
                .stream()
                .map(this::toStepVO)
                .collect(Collectors.toList());
    }

    public Object queryForTool(Long userId, String traceId, String status, Integer limit) {
        checkUser(userId);

        if (traceId != null && !traceId.isBlank()) {
            return detail(userId, traceId.trim());
        }

        List<AgentTraceVO> traces = list(userId, status, limit);
        return traces.stream()
                .map(trace -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("traceId", trace.getTraceId());
                    map.put("userQuestion", trace.getUserQuestion());
                    map.put("status", trace.getStatus());
                    map.put("errorMessage", trace.getErrorMessage());
                    map.put("totalLatencyMs", trace.getTotalLatencyMs());
                    map.put("createdTime", trace.getCreatedTime());
                    map.put("finishedTime", trace.getFinishedTime());
                    map.put("steps", stepSummary(userId, trace.getTraceId()));
                    return map;
                })
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> stepSummary(Long userId, String traceId) {
        return steps(userId, traceId).stream()
                .map(step -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("stepOrder", step.getStepOrder());
                    map.put("stepType", step.getStepType());
                    map.put("stepName", step.getStepName());
                    map.put("latencyMs", step.getLatencyMs());
                    map.put("status", step.getStatus());
                    map.put("errorMessage", step.getErrorMessage());
                    return map;
                })
                .collect(Collectors.toList());
    }

    private void finish(Long userId, String traceId, String status, String finalAnswer,
                        String errorMessage, long totalLatencyMs) {
        if (traceId == null || traceId.isBlank()) {
            return;
        }

        AgentTrace trace = getTraceAndCheckOwner(userId, traceId);
        trace.setStatus(status);
        trace.setFinalAnswer(truncate(finalAnswer));
        trace.setErrorMessage(truncate(errorMessage));
        trace.setTotalLatencyMs(totalLatencyMs);
        trace.setFinishedTime(LocalDateTime.now());
        agentTraceMapper.updateById(trace);
    }

    private AgentTrace getTraceAndCheckOwner(Long userId, String traceId) {
        checkUser(userId);

        if (traceId == null || traceId.isBlank()) {
            throw new BusinessException("traceId 不能为空");
        }

        LambdaQueryWrapper<AgentTrace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentTrace::getTraceId, traceId.trim())
                .eq(AgentTrace::getUserId, userId)
                .last("LIMIT 1");

        AgentTrace trace = agentTraceMapper.selectOne(wrapper);
        if (trace == null) {
            throw new BusinessException("Agent Trace 不存在");
        }
        return trace;
    }

    private AgentTraceVO toVO(AgentTrace trace) {
        return new AgentTraceVO(
                trace.getTraceId(),
                trace.getUserQuestion(),
                summary(trace.getFinalAnswer()),
                trace.getStatus(),
                trace.getErrorMessage(),
                trace.getTotalLatencyMs(),
                trace.getCreatedTime(),
                trace.getFinishedTime()
        );
    }

    private AgentTraceStepVO toStepVO(AgentTraceStep step) {
        return new AgentTraceStepVO(
                step.getStepOrder(),
                step.getStepType(),
                step.getStepName(),
                step.getInputJson(),
                step.getOutputJson(),
                step.getLatencyMs(),
                step.getStatus(),
                step.getErrorMessage(),
                step.getCreatedTime()
        );
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof String stringValue) {
            return truncate(stringValue);
        }

        try {
            return truncate(objectMapper.writeValueAsString(value));
        } catch (Exception e) {
            return truncate(String.valueOf(value));
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }

        if (value.length() <= MAX_TEXT_LENGTH) {
            return value;
        }

        return value.substring(0, MAX_TEXT_LENGTH);
    }

    private String summary(String value) {
        if (value == null) {
            return null;
        }

        if (value.length() <= SUMMARY_LENGTH) {
            return value;
        }

        return value.substring(0, SUMMARY_LENGTH);
    }

    private String normalizeStatus(String status) {
        String value = status.trim().toUpperCase();
        if (!List.of("RUNNING", "SUCCESS", "FAILED").contains(value)) {
            throw new BusinessException("不支持的 Agent Trace 状态：" + status);
        }
        return value;
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return 20;
        }
        return Math.min(limit, 100);
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }
}
