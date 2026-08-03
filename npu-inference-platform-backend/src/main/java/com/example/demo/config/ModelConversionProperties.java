package com.example.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "model.conversion")
public class ModelConversionProperties {

    private String workDir;

    private String pthToOnnxCommandTemplate;

    private String onnxToHxnnCommandTemplate;

    private Integer timeoutSeconds;

    public String getWorkDir() {
        return workDir;
    }

    public String getPthToOnnxCommandTemplate() {
        return pthToOnnxCommandTemplate;
    }

    public String getOnnxToHxnnCommandTemplate() {
        return onnxToHxnnCommandTemplate;
    }

    public Integer getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setWorkDir(String workDir) {
        this.workDir = workDir;
    }

    public void setPthToOnnxCommandTemplate(String pthToOnnxCommandTemplate) {
        this.pthToOnnxCommandTemplate = pthToOnnxCommandTemplate;
    }

    public void setOnnxToHxnnCommandTemplate(String onnxToHxnnCommandTemplate) {
        this.onnxToHxnnCommandTemplate = onnxToHxnnCommandTemplate;
    }

    public void setTimeoutSeconds(Integer timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
}
