package com.example.demo.service;

import com.example.demo.common.ToolRiskLevel;
import com.example.demo.exception.BusinessException;
import com.example.demo.vo.DocumentDetailVO;
import com.example.demo.vo.DocumentVO;
import com.example.demo.vo.SarInferResponse;
import com.example.demo.vo.SourceVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ToolExecutorService {

    private final NpuInferService npuInferService;
    private final DocumentService documentService;
    private final ObjectMapper objectMapper;
    private final RagService ragService;
    private final AgentPlatformToolService agentPlatformToolService;

    public ToolExecutorService(DocumentService documentService,
                               ObjectMapper objectMapper,
                               RagService ragService,
                               NpuInferService npuInferService,
                               AgentPlatformToolService agentPlatformToolService) {
        this.documentService = documentService;
        this.objectMapper = objectMapper;
        this.ragService = ragService;
        this.npuInferService = npuInferService;
        this.agentPlatformToolService = agentPlatformToolService;
    }

    /**
     * 工具风险等级映射表。
     *
     * 每个 Agent 可调用的工具都必须在此注册风险等级。
     * 这是安全边界的核心配置。
     */
    private static final Map<String, ToolRiskLevel> TOOL_RISK_MAP = new LinkedHashMap<>();

    static {
        // ===== READ_ONLY：只读查询类 =====
        TOOL_RISK_MAP.put("listDocuments",              ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("getDocumentDetail",          ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("ragSearch",                  ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryModelList",             ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryModelVersion",          ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryConversionTask",        ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryDeploymentTask",        ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryBatchInferenceTask",    ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryCompressionExperiment", ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryUnifiedTaskList",       ToolRiskLevel.READ_ONLY);
        TOOL_RISK_MAP.put("queryAgentTrace",            ToolRiskLevel.READ_ONLY);

        // ===== ANALYSIS：分析报告类 =====
        TOOL_RISK_MAP.put("generateModelReport",        ToolRiskLevel.ANALYSIS);
        TOOL_RISK_MAP.put("compareModelVersions",       ToolRiskLevel.ANALYSIS);
        TOOL_RISK_MAP.put("analyzeModelPerformance",    ToolRiskLevel.ANALYSIS);
        TOOL_RISK_MAP.put("analyzeSarImage",            ToolRiskLevel.ANALYSIS);

        // ===== 预留危险操作（当前暂无实际工具，但机制已就绪） =====
        // CREATE_TASK：创建模型转换任务、创建压缩实验等
        // DEPLOYMENT：触发部署、触发批量推理等
        // DELETE：删除模型、删除版本、删除文档等
        // 当后续新增这些工具时，在此注册即可自动接入安全机制
    }

    /**
     * 获取工具的风险等级。
     *
     * @param toolName 工具名称
     * @return 风险等级；未注册的工具返回 DANGEROUS（安全默认拒绝）
     */
    public ToolRiskLevel getRiskLevel(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            return ToolRiskLevel.DANGEROUS;
        }

        ToolRiskLevel level = TOOL_RISK_MAP.get(toolName);
        return level != null ? level : ToolRiskLevel.DANGEROUS;
    }

    /**
     * 获取已注册的所有工具及风险等级（供 LLM 决策 prompt 使用）。
     */
    public Map<String, ToolRiskLevel> getAllToolRiskLevels() {
        return new LinkedHashMap<>(TOOL_RISK_MAP);
    }

    public String execute(Long userId, String toolName, Map<String, Object> arguments) {
        // 安全检查：DELETE 类工具禁止 Agent 执行
        ToolRiskLevel riskLevel = getRiskLevel(toolName);
        if (riskLevel.isForbidden()) {
            throw new BusinessException(
                    "该操作属于删除类危险操作，当前 Agent 不允许直接执行。请前往管理后台手动操作。");
        }

        try {
            switch (toolName) {
                case "listDocuments":
                    return listDocuments(userId);
                case "getDocumentDetail":
                    return getDocumentDetail(userId, arguments);
                case "ragSearch":
                    return ragSearch(userId, arguments);
                case "analyzeSarImage":
                    return analyzeSarImage(userId, arguments);
                case "queryModelList":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryModelList(userId));
                case "queryModelVersion":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryModelVersion(
                            userId,
                            getOptionalLong(arguments, "modelId"),
                            getOptionalLong(arguments, "modelVersionId")
                    ));
                case "queryConversionTask":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryConversionTask(
                            userId,
                            getOptionalLong(arguments, "taskId"),
                            getOptionalInteger(arguments, "limit")
                    ));
                case "queryDeploymentTask":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryDeploymentTask(
                            userId,
                            getOptionalLong(arguments, "taskId"),
                            getOptionalInteger(arguments, "limit")
                    ));
                case "queryBatchInferenceTask":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryBatchInferenceTask(
                            userId,
                            getOptionalLong(arguments, "taskId"),
                            getOptionalInteger(arguments, "limit")
                    ));
                case "queryCompressionExperiment":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryCompressionExperiment(
                            userId,
                            getOptionalLong(arguments, "experimentId"),
                            getOptionalInteger(arguments, "limit")
                    ));
                case "generateModelReport":
                    return objectMapper.writeValueAsString(agentPlatformToolService.generateModelReport(
                            userId,
                            getOptionalLong(arguments, "modelId")
                    ));
                case "queryUnifiedTaskList":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryUnifiedTaskList(
                            userId,
                            getOptionalString(arguments, "taskType"),
                            getOptionalString(arguments, "status"),
                            getOptionalInteger(arguments, "limit")
                    ));
                case "queryAgentTrace":
                    return objectMapper.writeValueAsString(agentPlatformToolService.queryAgentTrace(
                            userId,
                            getOptionalString(arguments, "traceId"),
                            getOptionalString(arguments, "status"),
                            getOptionalInteger(arguments, "limit")
                    ));
                case "compareModelVersions":
                    return objectMapper.writeValueAsString(agentPlatformToolService.compareModelVersions(
                            userId,
                            getOptionalLong(arguments, "baseVersionId"),
                            getOptionalLong(arguments, "compareVersionId")
                    ));
                case "analyzeModelPerformance":
                    return objectMapper.writeValueAsString(agentPlatformToolService.analyzeModelPerformance(
                            userId,
                            getOptionalLong(arguments, "modelId")
                    ));
                default:
                    throw new BusinessException("不支持的工具：" + toolName);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("工具执行失败：" + e.getMessage());
        }
    }

    private String listDocuments(Long userId) throws Exception {
        List<DocumentVO> documents = documentService.listDocuments(userId);
        return objectMapper.writeValueAsString(documents);
    }

    private String getDocumentDetail(Long userId, Map<String, Object> arguments) throws Exception {
        if (arguments == null || !arguments.containsKey("documentId")) {
            throw new BusinessException("缺少参数 documentId");
        }

        Long documentId = Long.valueOf(String.valueOf(arguments.get("documentId")));
        DocumentDetailVO detail = documentService.getDocumentDetail(userId, documentId);
        return objectMapper.writeValueAsString(detail);
    }

    private String ragSearch(Long userId, Map<String, Object> arguments) throws Exception {
        if (arguments == null || !arguments.containsKey("question")) {
            throw new BusinessException("缺少参数 question");
        }

        String question = String.valueOf(arguments.get("question"));

        if (question == null || question.isBlank()) {
            throw new BusinessException("question 不能为空");
        }

        List<SourceVO> sources = ragService.searchSources(userId, question, 5);
        return objectMapper.writeValueAsString(sources);
    }

    private String analyzeSarImage(Long userId, Map<String, Object> arguments) throws Exception {
        if (arguments == null || !arguments.containsKey("imageName")) {
            throw new BusinessException("缺少参数 imageName");
        }

        String imageName = String.valueOf(arguments.get("imageName"));
        SarInferResponse response = npuInferService.mockAnalyzeByImageName(userId, imageName);
        return objectMapper.writeValueAsString(response);
    }

    private Long getOptionalLong(Map<String, Object> arguments, String key) {
        if (arguments == null || !arguments.containsKey(key) || arguments.get(key) == null) {
            return null;
        }

        String value = String.valueOf(arguments.get(key));

        if (value.isBlank() || "null".equalsIgnoreCase(value)) {
            return null;
        }

        try {
            return Long.valueOf(value);
        } catch (Exception e) {
            throw new BusinessException("参数 " + key + " 必须是数字");
        }
    }

    private Integer getOptionalInteger(Map<String, Object> arguments, String key) {
        if (arguments == null || !arguments.containsKey(key) || arguments.get(key) == null) {
            return null;
        }

        String value = String.valueOf(arguments.get(key));

        if (value.isBlank() || "null".equalsIgnoreCase(value)) {
            return null;
        }

        try {
            return Integer.valueOf(value);
        } catch (Exception e) {
            throw new BusinessException("参数 " + key + " 必须是数字");
        }
    }

    private String getOptionalString(Map<String, Object> arguments, String key) {
        if (arguments == null || !arguments.containsKey(key) || arguments.get(key) == null) {
            return null;
        }

        String value = String.valueOf(arguments.get(key)).trim();
        return value.isBlank() || "null".equalsIgnoreCase(value) ? null : value;
    }
}
