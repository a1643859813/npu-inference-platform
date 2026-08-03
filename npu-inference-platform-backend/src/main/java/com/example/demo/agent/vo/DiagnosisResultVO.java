package com.example.demo.agent.vo;

import java.util.List;

public class DiagnosisResultVO {

    private String errorMessage;
    private Object taskLog;
    private List<?> ragSources;
    private List<String> possibleReasons;
    private List<String> suggestions;

    public String getErrorMessage() { return errorMessage; }
    public Object getTaskLog() { return taskLog; }
    public List<?> getRagSources() { return ragSources; }
    public List<String> getPossibleReasons() { return possibleReasons; }
    public List<String> getSuggestions() { return suggestions; }

    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setTaskLog(Object taskLog) { this.taskLog = taskLog; }
    public void setRagSources(List<?> ragSources) { this.ragSources = ragSources; }
    public void setPossibleReasons(List<String> possibleReasons) { this.possibleReasons = possibleReasons; }
    public void setSuggestions(List<String> suggestions) { this.suggestions = suggestions; }
}
