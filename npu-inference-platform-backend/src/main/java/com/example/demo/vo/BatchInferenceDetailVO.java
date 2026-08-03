package com.example.demo.vo;

import java.util.List;

public class BatchInferenceDetailVO {

    private BatchInferenceTaskVO task;

    private List<BatchInferenceItemVO> items;

    public BatchInferenceDetailVO(BatchInferenceTaskVO task, List<BatchInferenceItemVO> items) {
        this.task = task;
        this.items = items;
    }

    public BatchInferenceTaskVO getTask() {
        return task;
    }

    public List<BatchInferenceItemVO> getItems() {
        return items;
    }
}
