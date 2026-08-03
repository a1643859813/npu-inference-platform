package com.example.demo.agent.vo;

public class AgentChatResponse {

    private String answer;
    private String intent;
    private String selectedTool;
    private Long traceId;
    private Long latencyMs;
    private String status;
    private String errorMessage;

    public AgentChatResponse(String answer, String intent, String selectedTool,
                             Long traceId, Long latencyMs, String status, String errorMessage) {
        this.answer = answer;
        this.intent = intent;
        this.selectedTool = selectedTool;
        this.traceId = traceId;
        this.latencyMs = latencyMs;
        this.status = status;
        this.errorMessage = errorMessage;
    }

    public String getAnswer() { return answer; }
    public String getIntent() { return intent; }
    public String getSelectedTool() { return selectedTool; }
    public Long getTraceId() { return traceId; }
    public Long getLatencyMs() { return latencyMs; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
}
