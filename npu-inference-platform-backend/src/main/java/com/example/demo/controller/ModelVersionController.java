package com.example.demo.controller;

import com.example.demo.audit.AuditLog;
import com.example.demo.common.Result;
import com.example.demo.dto.UpdateModelVersionRequest;
import com.example.demo.service.ModelVersionService;
import com.example.demo.vo.ModelVersionVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模型版本管理接口。
 */
@RestController
public class ModelVersionController {

    private final ModelVersionService modelVersionService;

    public ModelVersionController(ModelVersionService modelVersionService) {
        this.modelVersionService = modelVersionService;
    }

    /**
     * 上传模型版本文件。
     *
     * POST /models/{modelId}/versions
     *
     * form-data:
     * versionName: v1-hxnn
     * format: HXNN
     * accuracy: 0.980125
     * file: sar_res_preBuild.hxnn
     */
    @PostMapping(
            value = "/models/{modelId}/versions",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Result<ModelVersionVO> uploadVersion(
            @PathVariable("modelId") Long modelId,
            @RequestParam("versionName") String versionName,
            @RequestParam("format") String format,
            @RequestParam(value = "accuracy", required = false) BigDecimal accuracy,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelVersionService.uploadVersion(
                currentUserId,
                modelId,
                versionName,
                format,
                accuracy,
                file
        ));
    }

    /**
     * 查询某个模型下的版本列表。
     *
     * GET /models/{modelId}/versions
     */
    @GetMapping("/models/{modelId}/versions")
    public Result<List<ModelVersionVO>> listVersions(
            @PathVariable("modelId") Long modelId,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelVersionService.listVersions(currentUserId, modelId));
    }

    /**
     * 查询模型版本详情。
     *
     * GET /model-versions/{versionId}
     */
    @GetMapping("/model-versions/{versionId}")
    public Result<ModelVersionVO> detail(
            @PathVariable("versionId") Long versionId,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelVersionService.getVersionDetail(currentUserId, versionId));
    }

    /**
     * 获取模型版本 MinIO 预签名下载链接。
     *
     * GET /models/versions/{versionId}/download-url
     */
    @GetMapping("/models/versions/{versionId}/download-url")
    public Result<String> downloadUrl(
            @PathVariable("versionId") Long versionId,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelVersionService.getDownloadUrl(currentUserId, versionId));
    }

    /**
     * 修改模型版本元信息。
     *
     * PUT /model-versions/{versionId}
     */
    @PutMapping("/model-versions/{versionId}")
    public Result<ModelVersionVO> update(
            @PathVariable("versionId") Long versionId,
            @Valid @RequestBody UpdateModelVersionRequest requestBody,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelVersionService.updateVersion(
                currentUserId,
                versionId,
                requestBody
        ));
    }

    /**
     * 删除模型版本。
     *
     * DELETE /model-versions/{versionId}
     */
    @DeleteMapping("/model-versions/{versionId}")
    @AuditLog(module = "MODEL_ASSET", action = "DELETE_VERSION")
    public Result<Void> delete(
            @PathVariable("versionId") Long versionId,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        modelVersionService.deleteVersion(currentUserId, versionId);

        return Result.success();
    }
}