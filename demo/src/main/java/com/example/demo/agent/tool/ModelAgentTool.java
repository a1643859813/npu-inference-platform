package com.example.demo.agent.tool;

import com.example.demo.service.ModelAssetService;
import com.example.demo.vo.ModelVO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ModelAgentTool {

    private final ModelAssetService modelAssetService;

    public ModelAgentTool(ModelAssetService modelAssetService) {
        this.modelAssetService = modelAssetService;
    }

    public List<ModelVO> listModels(Long userId) {
        return modelAssetService.listModels(userId);
    }

    public ModelVO getModelDetail(Long userId, Long modelId) {
        return modelAssetService.getModelDetail(userId, modelId);
    }
}
