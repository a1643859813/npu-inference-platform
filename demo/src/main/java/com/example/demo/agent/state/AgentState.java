package com.example.demo.agent.state;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class AgentState {

    private Long userId;
    private String conversationId;
    private String userMessage;
    private String intent;
    private Map<String, Object> slots = new HashMap<>();
    private String selectedTool;
    private Object toolResult;
    private String toolResultSummary;
    private String ragContext;
    private String finalAnswer;
    private Long traceId;
    private String status;
    private String errorMessage;
    private LocalDateTime createdTime;
    private Long startTimeMillis;
    private Long latencyMs;

    public Long getUserId() { return userId; }
    public String getConversationId() { return conversationId; }
    public String getUserMessage() { return userMessage; }
    public String getIntent() { return intent; }
    public Map<String, Object> getSlots() { return slots; }
    public String getSelectedTool() { return selectedTool; }
    public Object getToolResult() { return toolResult; }
    public String getToolResultSummary() { return toolResultSummary; }
    public String getRagContext() { return ragContext; }
    public String getFinalAnswer() { return finalAnswer; }
    public Long getTraceId() { return traceId; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public Long getStartTimeMillis() { return startTimeMillis; }
    public Long getLatencyMs() { return latencyMs; }

    public void setUserId(Long userId) { this.userId = userId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }
    public void setIntent(String intent) { this.intent = intent; }
    public void setSlots(Map<String, Object> slots) { this.slots = slots == null ? new HashMap<>() : slots; }
    public void setSelectedTool(String selectedTool) { this.selectedTool = selectedTool; }
    public void setToolResult(Object toolResult) { this.toolResult = toolResult; }
    public void setToolResultSummary(String toolResultSummary) { this.toolResultSummary = toolResultSummary; }
    public void setRagContext(String ragContext) { this.ragContext = ragContext; }
    public void setFinalAnswer(String finalAnswer) { this.finalAnswer = finalAnswer; }
    public void setTraceId(Long traceId) { this.traceId = traceId; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setStartTimeMillis(Long startTimeMillis) { this.startTimeMillis = startTimeMillis; }
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }
}
