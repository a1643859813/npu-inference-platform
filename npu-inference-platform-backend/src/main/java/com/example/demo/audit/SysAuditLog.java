package com.example.demo.audit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sys_audit_log")
public class SysAuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long operatorId;
    private String operatorRole;
    private String module;
    private String action;
    private String httpMethod;
    private String requestUri;
    private String clientIp;
    private String requestSummary;
    private String status;
    private String errorMessage;
    private Long latencyMs;
    private LocalDateTime createdTime;

    public Long getId() { return id; }
    public String getTraceId() { return traceId; }
    public Long getOperatorId() { return operatorId; }
    public String getOperatorRole() { return operatorRole; }
    public String getModule() { return module; }
    public String getAction() { return action; }
    public String getHttpMethod() { return httpMethod; }
    public String getRequestUri() { return requestUri; }
    public String getClientIp() { return clientIp; }
    public String getRequestSummary() { return requestSummary; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Long getLatencyMs() { return latencyMs; }
    public LocalDateTime getCreatedTime() { return createdTime; }

    public void setId(Long id) { this.id = id; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public void setOperatorRole(String operatorRole) { this.operatorRole = operatorRole; }
    public void setModule(String module) { this.module = module; }
    public void setAction(String action) { this.action = action; }
    public void setHttpMethod(String httpMethod) { this.httpMethod = httpMethod; }
    public void setRequestUri(String requestUri) { this.requestUri = requestUri; }
    public void setClientIp(String clientIp) { this.clientIp = clientIp; }
    public void setRequestSummary(String requestSummary) { this.requestSummary = requestSummary; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
