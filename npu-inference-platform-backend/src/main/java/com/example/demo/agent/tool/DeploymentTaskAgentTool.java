package com.example.demo.agent.tool;

import com.example.demo.service.DeploymentTaskService;
import com.example.demo.vo.DeploymentTaskVO;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class DeploymentTaskAgentTool {

    private final DeploymentTaskService deploymentTaskService;

    public DeploymentTaskAgentTool(DeploymentTaskService deploymentTaskService) {
        this.deploymentTaskService = deploymentTaskService;
    }

    public List<DeploymentTaskVO> listDeploymentTasks(Long userId, String status) {
        return deploymentTaskService.listTasks(userId).stream()
                .filter(task -> status == null || status.isBlank() || status.equalsIgnoreCase(task.getStatus()))
                .collect(Collectors.toList());
    }

    public DeploymentTaskVO getDeploymentTaskDetail(Long userId, Long taskId) {
        return deploymentTaskService.getTaskDetail(userId, taskId);
    }

    public List<DeploymentTaskVO> listFailedDeploymentTasks(Long userId) {
        return listDeploymentTasks(userId, "FAILED");
    }

    public DeploymentTaskVO getLatestDeploymentTask(Long userId) {
        return deploymentTaskService.listTasks(userId).stream()
                .max(Comparator.comparing(DeploymentTaskVO::getCreatedTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);
    }
}
