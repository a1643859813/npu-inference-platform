package com.example.demo.controller;

import com.example.demo.audit.AuditLog;
import com.example.demo.common.Result;
import com.example.demo.dto.CreateModelRequest;
import com.example.demo.dto.UpdateModelRequest;
import com.example.demo.service.ModelAssetService;
import com.example.demo.vo.ModelVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 模型资产管理接口。
 */
@RestController
@RequestMapping("/models")
public class ModelAssetController {

    private final ModelAssetService modelAssetService;

    public ModelAssetController(ModelAssetService modelAssetService) {
        this.modelAssetService = modelAssetService;
    }

    /**
     * 创建模型。
     *
     * POST /models
     */
    @PostMapping
    public Result<ModelVO> create(@Valid @RequestBody CreateModelRequest requestBody,
                                  HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelAssetService.createModel(currentUserId, requestBody));
    }

    /**
     * 查询当前用户模型列表。
     *
     * GET /models
     */
    @GetMapping
    public Result<List<ModelVO>> list(HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelAssetService.listModels(currentUserId));
    }

    /**
     * 查询模型详情。
     *
     * GET /models/{id}
     */
    @GetMapping("/{id}")
    public Result<ModelVO> detail(@PathVariable("id") Long id,
                                  HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelAssetService.getModelDetail(currentUserId, id));
    }

    /**
     * 修改模型。
     *
     * PUT /models/{id}
     */
    @PutMapping("/{id}")
    public Result<ModelVO> update(@PathVariable("id") Long id,
                                  @Valid @RequestBody UpdateModelRequest requestBody,
                                  HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelAssetService.updateModel(currentUserId, id, requestBody));
    }

    /**
     * 删除模型。
     *
     * DELETE /models/{id}
     */
    @DeleteMapping("/{id}")
    @AuditLog(module = "MODEL_ASSET", action = "DELETE_MODEL")
    public Result<Void> delete(@PathVariable("id") Long id,
                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        modelAssetService.deleteModel(currentUserId, id);

        return Result.success();
    }

}