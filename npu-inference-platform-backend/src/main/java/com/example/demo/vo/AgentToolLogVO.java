package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * Agent 工具调用日志返回对象。
 */
public class AgentToolLogVO {

    private Long id;

    private String userMessage;

    private String toolName;

    private String argumentsJson;

    private String toolResult;

    private Integer success;

    private String errorMessage;

    private LocalDateTime createdTime;

    public AgentToolLogVO(Long id,
                          String userMessage,
                          String toolName,
                          String argumentsJson,
                          String toolResult,
                          Integer success,
                          String errorMessage,
                          LocalDateTime createdTime) {
        this.id = id;
        this.userMessage = userMessage;
        this.toolName = toolName;
        this.argumentsJson = argumentsJson;
        this.toolResult = toolResult;
        this.success = success;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
    }

    public Long getId() {
        return id;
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
}