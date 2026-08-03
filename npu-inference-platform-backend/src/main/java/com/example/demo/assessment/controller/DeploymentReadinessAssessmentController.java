package com.example.demo.assessment.controller;

import com.example.demo.assessment.service.DeploymentReadinessAssessmentService;
import com.example.demo.assessment.vo.DeploymentReadinessAssessmentVO;
import com.example.demo.assessment.vo.DeploymentReadinessReportVO;
import com.example.demo.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/deployment-readiness")
public class DeploymentReadinessAssessmentController {

    private final DeploymentReadinessAssessmentService assessmentService;

    public DeploymentReadinessAssessmentController(DeploymentReadinessAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @PostMapping("/assess/model/{modelId}")
    public Result<DeploymentReadinessReportVO> assessModel(@PathVariable("modelId") Long modelId,
                                                           HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(assessmentService.assessByModelId(currentUserId, modelId));
    }

    @PostMapping("/assess/version/{modelVersionId}")
    public Result<DeploymentReadinessReportVO> assessVersion(@PathVariable("modelVersionId") Long modelVersionId,
                                                             HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(assessmentService.assessByModelVersionId(currentUserId, modelVersionId));
    }

    @GetMapping("/reports/{assessmentId}")
    public Result<DeploymentReadinessReportVO> report(@PathVariable("assessmentId") Long assessmentId,
                                                      HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(assessmentService.getAssessmentReport(currentUserId, assessmentId));
    }

    @GetMapping("/reports")
    public Result<List<DeploymentReadinessAssessmentVO>> reports(@RequestParam(value = "modelId", required = false) Long modelId,
                                                                 HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(assessmentService.listAssessments(currentUserId, modelId));
    }

    @GetMapping("/reports/latest")
    public Result<DeploymentReadinessReportVO> latest(@RequestParam("modelId") Long modelId,
                                                      HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");
        return Result.success(assessmentService.getLatestAssessment(currentUserId, modelId));
    }
}
