package com.example.demo.agent.vo;

import java.time.LocalDateTime;

public class AgentTraceVO {

    private Long id;
    private String conversationId;
    private String userMessage;
    private String intent;
    private String slots;
    private String toolName;
    private String toolArgs;
    private String toolResult;
    private String finalAnswer;
    private String status;
    private String errorMessage;
    private Long latencyMs;
    private LocalDateTime createdTime;

    public AgentTraceVO(Long id, String conversationId, String userMessage, String intent,
                        String slots, String toolName, String toolArgs, String toolResult,
                        String finalAnswer, String status, String errorMessage,
                        Long latencyMs, LocalDateTime createdTime) {
        this.id = id;
        this.conversationId = conversationId;
        this.userMessage = userMessage;
        this.intent = intent;
        this.slots = slots;
        this.toolName = toolName;
        this.toolArgs = toolArgs;
        this.toolResult = toolResult;
        this.finalAnswer = finalAnswer;
        this.status = status;
        this.errorMessage = errorMessage;
        this.latencyMs = latencyMs;
        this.createdTime = createdTime;
    }

    public Long getId() { return id; }
    public String getConversationId() { return conversationId; }
    public String getUserMessage() { return userMessage; }
    public String getIntent() { return intent; }
    public String getSlots() { return slots; }
    public String getToolName() { return toolName; }
    public String getToolArgs() { return toolArgs; }
    public String getToolResult() { return toolResult; }
    public String getFinalAnswer() { return finalAnswer; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Long getLatencyMs() { return latencyMs; }
    public LocalDateTime getCreatedTime() { return createdTime; }
}
