package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

/**
 * 修改模型版本元信息请求。
 *
 * 注意：
 * 这里只修改元信息，不修改文件本身。
 * 如果要换文件，建议重新上传一个新版本。
 */
public class UpdateModelVersionRequest {

    @NotBlank(message = "版本名称不能为空")
    private String versionName;

    @NotBlank(message = "模型格式不能为空")
    private String format;

    private BigDecimal accuracy;

    @NotBlank(message = "状态不能为空")
    private String status;

    public String getVersionName() {
        return versionName;
    }

    public String getFormat() {
        return format;
    }

    public BigDecimal getAccuracy() {
        return accuracy;
    }

    public String getStatus() {
        return status;
    }

    public void setVersionName(String versionName) {
        this.versionName = versionName;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public void setAccuracy(BigDecimal accuracy) {
        this.accuracy = accuracy;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}