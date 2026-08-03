package com.example.demo.agent.tool;

import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.vo.ModelConversionTaskVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class ModelConversionAgentTool {

    private final ModelConversionTaskService modelConversionTaskService;

    public ModelConversionAgentTool(ModelConversionTaskService modelConversionTaskService) {
        this.modelConversionTaskService = modelConversionTaskService;
    }

    public List<ModelConversionTaskVO> listConversionTasks(Long userId, String status, String conversionType) {
        return modelConversionTaskService.list(userId, status, conversionType);
    }

    public ModelConversionTaskVO getConversionTaskDetail(Long userId, Long taskId) {
        return modelConversionTaskService.detail(userId, taskId);
    }

    public List<ModelConversionTaskVO> listFailedConversionTasks(Long userId) {
        return modelConversionTaskService.list(userId, "FAILED", null);
    }
}
