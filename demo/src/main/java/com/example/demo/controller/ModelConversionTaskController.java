package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.CreateModelConversionTaskRequest;
import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.vo.ModelConversionTaskVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/model-conversion-tasks")
public class ModelConversionTaskController {

    private final ModelConversionTaskService modelConversionTaskService;

    public ModelConversionTaskController(ModelConversionTaskService modelConversionTaskService) {
        this.modelConversionTaskService = modelConversionTaskService;
    }

    @PostMapping
    public Result<ModelConversionTaskVO> create(
            @Valid @RequestBody CreateModelConversionTaskRequest requestBody,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelConversionTaskService.createAndRun(currentUserId, requestBody));
    }

    @GetMapping
    public Result<List<ModelConversionTaskVO>> list(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "conversionType", required = false) String conversionType,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelConversionTaskService.list(currentUserId, status, conversionType));
    }

    @GetMapping("/{id}")
    public Result<ModelConversionTaskVO> detail(@PathVariable("id") Long id,
                                                HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(modelConversionTaskService.detail(currentUserId, id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id,
                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        modelConversionTaskService.delete(currentUserId, id);

        return Result.success();
    }
}
