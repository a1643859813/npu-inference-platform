package com.example.demo.assessment.vo;

public class FailedInferenceItemVO {

    private Long itemId;
    private String inputFilename;
    private String status;
    private String errorMessage;

    public Long getItemId() { return itemId; }
    public String getInputFilename() { return inputFilename; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }

    public void setItemId(Long itemId) { this.itemId = itemId; }
    public void setInputFilename(String inputFilename) { this.inputFilename = inputFilename; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
