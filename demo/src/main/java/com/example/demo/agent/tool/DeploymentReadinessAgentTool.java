package com.example.demo.agent.tool;

import com.example.demo.assessment.service.DeploymentReadinessAssessmentService;
import com.example.demo.assessment.vo.DeploymentReadinessAssessmentVO;
import com.example.demo.assessment.vo.DeploymentReadinessReportVO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DeploymentReadinessAgentTool {

    private final DeploymentReadinessAssessmentService assessmentService;

    public DeploymentReadinessAgentTool(DeploymentReadinessAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    public DeploymentReadinessReportVO assessModelReadiness(Long userId, Long modelId) {
        return assessmentService.assessByModelId(userId, modelId);
    }

    public DeploymentReadinessReportVO assessModelVersionReadiness(Long userId, Long modelVersionId) {
        return assessmentService.assessByModelVersionId(userId, modelVersionId);
    }

    public DeploymentReadinessReportVO getLatestReadinessReport(Long userId, Long modelId) {
        return assessmentService.getLatestAssessment(userId, modelId);
    }

    public List<DeploymentReadinessAssessmentVO> listReadinessReports(Long userId, Long modelId) {
        return assessmentService.listAssessments(userId, modelId);
    }
}
