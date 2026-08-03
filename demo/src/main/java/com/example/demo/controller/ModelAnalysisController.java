package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.ModelAnalysisService;
import com.example.demo.vo.BatchInferenceCompareVO;
import com.example.demo.vo.ModelAnalysisReportVO;
import com.example.demo.vo.ModelCompareVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/model-analysis")
public class ModelAnalysisController {

    private final ModelAnalysisService modelAnalysisService;

    public ModelAnalysisController(ModelAnalysisService modelAnalysisService) {
        this.modelAnalysisService = modelAnalysisService;
    }

    @GetMapping("/compare")
    public Result<ModelCompareVO> compare(
            @RequestParam("baseVersionId") Long baseVersionId,
            @RequestParam("compareVersionId") Long compareVersionId,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(modelAnalysisService.compareModelVersions(currentUserId, baseVersionId, compareVersionId));
    }

    @GetMapping("/report")
    public Result<ModelAnalysisReportVO> report(@RequestParam("modelId") Long modelId,
                                                HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(modelAnalysisService.analyzeModel(currentUserId, modelId));
    }

    @GetMapping("/batch-compare")
    public Result<BatchInferenceCompareVO> batchCompare(
            @RequestParam("baseBatchTaskId") Long baseBatchTaskId,
            @RequestParam("compareBatchTaskId") Long compareBatchTaskId,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(modelAnalysisService.compareBatchTasks(currentUserId, baseBatchTaskId, compareBatchTaskId));
    }
}
