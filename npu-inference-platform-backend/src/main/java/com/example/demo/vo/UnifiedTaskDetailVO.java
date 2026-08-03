package com.example.demo.vo;

public class UnifiedTaskDetailVO {

    private UnifiedTaskVO task;
    private Object detail;

    public UnifiedTaskDetailVO(UnifiedTaskVO task, Object detail) {
        this.task = task;
        this.detail = detail;
    }

    public UnifiedTaskVO getTask() { return task; }
    public Object getDetail() { return detail; }
}
