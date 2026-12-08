package com.example.demo.mq;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("task_outbox_message")
public class TaskOutboxMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String eventKey;
    private String exchangeName;
    private String routingKey;
    private String taskType;
    private Long taskId;
    private String payloadJson;
    private String status;
    private Integer retryCount;
    private String lastError;
    private LocalDateTime nextRetryTime;
    private LocalDateTime createdTime;
    private LocalDateTime sentTime;

    public Long getId() { return id; }
    public String getEventKey() { return eventKey; }
    public String getExchangeName() { return exchangeName; }
    public String getRoutingKey() { return routingKey; }
    public String getTaskType() { return taskType; }
    public Long getTaskId() { return taskId; }
    public String getPayloadJson() { return payloadJson; }
    public String getStatus() { return status; }
    public Integer getRetryCount() { return retryCount; }
    public String getLastError() { return lastError; }
    public LocalDateTime getNextRetryTime() { return nextRetryTime; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getSentTime() { return sentTime; }

    public void setId(Long id) { this.id = id; }
    public void setEventKey(String eventKey) { this.eventKey = eventKey; }
    public void setExchangeName(String exchangeName) { this.exchangeName = exchangeName; }
    public void setRoutingKey(String routingKey) { this.routingKey = routingKey; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }
    public void setStatus(String status) { this.status = status; }
    public void setRetryCount(Integer retryCount) { this.retryCount = retryCount; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public void setNextRetryTime(LocalDateTime nextRetryTime) { this.nextRetryTime = nextRetryTime; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setSentTime(LocalDateTime sentTime) { this.sentTime = sentTime; }
}
