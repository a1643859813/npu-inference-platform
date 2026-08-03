package com.example.demo.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "agent")
public class AgentProperties {

    private boolean enabled = true;
    private boolean traceEnabled = true;
    private int maxToolResultLength = 8000;
    private boolean readonlyMode = true;

    public boolean isEnabled() { return enabled; }
    public boolean isTraceEnabled() { return traceEnabled; }
    public int getMaxToolResultLength() { return maxToolResultLength; }
    public boolean isReadonlyMode() { return readonlyMode; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setTraceEnabled(boolean traceEnabled) { this.traceEnabled = traceEnabled; }
    public void setMaxToolResultLength(int maxToolResultLength) { this.maxToolResultLength = maxToolResultLength; }
    public void setReadonlyMode(boolean readonlyMode) { this.readonlyMode = readonlyMode; }
}
