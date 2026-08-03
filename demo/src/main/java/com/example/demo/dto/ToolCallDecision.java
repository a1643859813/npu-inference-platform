package com.example.demo.dto;

import java.util.Map;

/**
 * 模型返回的工具调用决策。
 *
 * 例如：
 * {
 *   "needTool": true,
 *   "toolName": "listDocuments",
 *   "arguments": {}
 * }
 */
public class ToolCallDecision {

    private Boolean needTool;

    private String toolName;

    private Map<String, Object> arguments;

    public Boolean getNeedTool() {
        return needTool;
    }

    public void setNeedTool(Boolean needTool) {
        this.needTool = needTool;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public Map<String, Object> getArguments() {
        return arguments;
    }

    public void setArguments(Map<String, Object> arguments) {
        this.arguments = arguments;
    }
}