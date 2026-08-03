package com.example.demo.agent.vo;

public class AgentToolCallRecord {

    private String toolName;
    private Object arguments;
    private Object result;
    private Long latencyMs;
    private String status;

    public AgentToolCallRecord(String toolName, Object arguments, Object result, Long latencyMs, String status) {
        this.toolName = toolName;
        this.arguments = arguments;
        this.result = result;
        this.latencyMs = latencyMs;
        this.status = status;
    }

    public String getToolName() { return toolName; }
    public Object getArguments() { return arguments; }
    public Object getResult() { return result; }
    public Long getLatencyMs() { return latencyMs; }
    public String getStatus() { return status; }
}
