package com.example.demo.agent.tool;

import com.example.demo.agent.vo.BatchInferenceSummaryVO;
import com.example.demo.service.BatchInferenceService;
import com.example.demo.vo.BatchInferenceDetailVO;
import com.example.demo.vo.BatchInferenceItemVO;
import com.example.demo.vo.BatchInferenceTaskVO;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class BatchInferenceAgentTool {

    private final BatchInferenceService batchInferenceService;

    public BatchInferenceAgentTool(BatchInferenceService batchInferenceService) {
        this.batchInferenceService = batchInferenceService;
    }

    public List<BatchInferenceTaskVO> listBatchInferenceTasks(Long userId, String status) {
        return batchInferenceService.listTasks(userId).stream()
                .filter(task -> status == null || status.isBlank() || status.equalsIgnoreCase(task.getStatus()))
                .collect(Collectors.toList());
    }

    public BatchInferenceDetailVO getBatchInferenceDetail(Long userId, Long taskId) {
        return batchInferenceService.getBatchDetail(userId, taskId);
    }

    public BatchInferenceDetailVO getLatestBatchInference(Long userId) {
        BatchInferenceTaskVO latest = batchInferenceService.listTasks(userId).stream()
                .max(Comparator.comparing(BatchInferenceTaskVO::getCreatedTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);
        return latest == null ? null : batchInferenceService.getBatchDetail(userId, latest.getId());
    }

    public BatchInferenceSummaryVO summarizeBatchInference(Long userId, Long taskId) {
        BatchInferenceDetailVO detail = taskId == null ? getLatestBatchInference(userId) : getBatchInferenceDetail(userId, taskId);
        if (detail == null || detail.getTask() == null) {
            return null;
        }

        List<BatchInferenceItemVO> items = detail.getItems() == null ? List.of() : detail.getItems();
        BatchInferenceSummaryVO summary = new BatchInferenceSummaryVO();
        summary.setTaskId(detail.getTask().getId());
        summary.setTaskName(detail.getTask().getTaskName());
        summary.setTotalCount(detail.getTask().getTotalCount());
        summary.setSuccessCount(detail.getTask().getSuccessCount());
        summary.setFailedCount(detail.getTask().getFailedCount());
        summary.setAvgLatencyMs(detail.getTask().getAvgLatencyMs());
        summary.setStatus(detail.getTask().getStatus());
        summary.setTargetDistribution(items.stream()
                .filter(item -> Boolean.TRUE.equals(item.getSuccess()))
                .filter(item -> item.getTarget() != null && !item.getTarget().isBlank())
                .collect(Collectors.groupingBy(BatchInferenceItemVO::getTarget, Collectors.counting())));
        summary.setMinConfidenceItem(items.stream()
                .filter(item -> Boolean.TRUE.equals(item.getSuccess()))
                .filter(item -> item.getConfidence() != null)
                .min(Comparator.comparing(BatchInferenceItemVO::getConfidence))
                .orElse(null));
        summary.setMaxConfidenceItem(items.stream()
                .filter(item -> Boolean.TRUE.equals(item.getSuccess()))
                .filter(item -> item.getConfidence() != null)
                .max(Comparator.comparing(BatchInferenceItemVO::getConfidence))
                .orElse(null));
        summary.setFailedItems(items.stream()
                .filter(item -> !Boolean.TRUE.equals(item.getSuccess()))
                .collect(Collectors.toList()));
        return summary;
    }
}
