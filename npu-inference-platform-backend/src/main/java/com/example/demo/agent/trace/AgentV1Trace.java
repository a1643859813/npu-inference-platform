package com.example.demo.agent.trace;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("agent_v1_trace")
public class AgentV1Trace {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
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

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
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

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }
    public void setIntent(String intent) { this.intent = intent; }
    public void setSlots(String slots) { this.slots = slots; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public void setToolArgs(String toolArgs) { this.toolArgs = toolArgs; }
    public void setToolResult(String toolResult) { this.toolResult = toolResult; }
    public void setFinalAnswer(String finalAnswer) { this.finalAnswer = finalAnswer; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
