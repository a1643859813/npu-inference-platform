package com.example.demo.agent.tool;

import com.example.demo.service.ModelVersionService;
import com.example.demo.vo.ModelVersionVO;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ModelVersionAgentTool {

    private final ModelVersionService modelVersionService;

    public ModelVersionAgentTool(ModelVersionService modelVersionService) {
        this.modelVersionService = modelVersionService;
    }

    public List<ModelVersionVO> listModelVersions(Long userId, Long modelId) {
        return modelVersionService.listVersions(userId, modelId);
    }

    public ModelVersionVO getModelVersionDetail(Long userId, Long versionId) {
        return modelVersionService.getVersionDetail(userId, versionId);
    }

    public Map<String, Object> checkModelVersionCanDeploy(Long userId, Long versionId) {
        ModelVersionVO version = getModelVersionDetail(userId, versionId);
        boolean canDeploy = "HXNN".equalsIgnoreCase(version.getFormat());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("modelVersionId", version.getId());
        result.put("versionName", version.getVersionName());
        result.put("format", version.getFormat());
        result.put("canDeploy", canDeploy);
        result.put("message", canDeploy ? "该模型版本为 HXNN，可直接用于板端推理。" : "该模型版本不是 HXNN，需要先转换为 HXNN 后再上板推理。");
        return result;
    }
}
