package com.example.demo.agent.vo;

public class AgentToolResult {

    private boolean success;
    private Object data;
    private String message;

    public AgentToolResult(boolean success, Object data, String message) {
        this.success = success;
        this.data = data;
        this.message = message;
    }

    public static AgentToolResult success(Object data) {
        return new AgentToolResult(true, data, null);
    }

    public static AgentToolResult fail(String message) {
        return new AgentToolResult(false, null, message);
    }

    public boolean isSuccess() { return success; }
    public Object getData() { return data; }
    public String getMessage() { return message; }
}
