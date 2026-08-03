package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * Agent 工具调用日志实体类。
 *
 * 用于记录每次 Agent 调用了什么工具、参数是什么、结果是什么。
 */
@TableName("agent_tool_log")
public class AgentToolLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String userMessage;

    private String toolName;

    private String argumentsJson;

    private String toolResult;

    private Integer success;

    private String errorMessage;

    private LocalDateTime createdTime;

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public String getToolName() {
        return toolName;
    }

    public String getArgumentsJson() {
        return argumentsJson;
    }

    public String getToolResult() {
        return toolResult;
    }

    public Integer getSuccess() {
        return success;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setUserMessage(String userMessage) {
        this.userMessage = userMessage;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public void setArgumentsJson(String argumentsJson) {
        this.argumentsJson = argumentsJson;
    }

    public void setToolResult(String toolResult) {
        this.toolResult = toolResult;
    }

    public void setSuccess(Integer success) {
        this.success = success;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void setCreatedTime(LocalDateTime createdTime) {
        this.createdTime = createdTime;
    }
}