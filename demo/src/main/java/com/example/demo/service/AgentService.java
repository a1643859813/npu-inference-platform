package com.example.demo.service;

import com.example.demo.common.ToolRiskLevel;
import com.example.demo.dto.AgentRequest;
import com.example.demo.dto.ToolCallDecision;
import com.example.demo.exception.BusinessException;
import com.example.demo.vo.AgentResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final LlmService llmService;
    private final ToolExecutorService toolExecutorService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ToolLogService toolLogService;
    private final AgentTraceService agentTraceService;
    private final AgentConfirmationService agentConfirmationService;

    public AgentService(LlmService llmService,
                        ToolExecutorService toolExecutorService,
                        ToolLogService toolLogService,
                        AgentTraceService agentTraceService,
                        AgentConfirmationService agentConfirmationService) {
        this.llmService = llmService;
        this.toolExecutorService = toolExecutorService;
        this.toolLogService = toolLogService;
        this.agentTraceService = agentTraceService;
        this.agentConfirmationService = agentConfirmationService;
    }

    public AgentResponse chat(Long userId, AgentRequest request) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        String userMessage = request.getMessage();
        long traceStart = System.nanoTime();
        String traceId = agentTraceService.startTrace(userId, userMessage);
        int[] stepOrder = {1};

        try {
            PlatformToolRoute route = tryRoutePlatformTool(userMessage);

            if (route.isMatched()) {
                ToolRiskLevel riskLevel = route.getRiskLevel();

                // DELETE 类：直接拒绝，不创建确认
                if (riskLevel.isForbidden()) {
                    String rejectMsg = "该操作属于删除类危险操作，当前 Agent 不允许直接执行。请前往管理后台手动操作。";
                    agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                            "SAFETY", "safetyCheck", userMessage, rejectMsg,
                            elapsedMillis(traceStart), "SUCCESS", null);
                    recordFinalStep(userId, traceId, stepOrder, userMessage, rejectMsg);
                    agentTraceService.finishSuccess(userId, traceId, rejectMsg, elapsedMillis(traceStart));

                    AgentResponse response = new AgentResponse(rejectMsg, false, null, traceId);
                    response.setRiskLevel(riskLevel.name());
                    return response;
                }

                // CREATE_TASK / DEPLOYMENT / DANGEROUS：需要二次确认
                if (riskLevel.isNeedConfirmation()) {
                    return handleDangerousTool(userId, traceId, stepOrder, userMessage,
                            route.getToolName(), route.getArguments(), riskLevel, traceStart);
                }

                // READ_ONLY / ANALYSIS：直接执行（原有逻辑不变）
                log.info("local platform tool matched, toolName={}, riskLevel={}, arguments={}",
                        route.getToolName(), riskLevel, route.getArguments());

                String toolResult = executeToolWithTrace(userId, traceId, stepOrder, userMessage,
                        route.getToolName(), route.getArguments());

                String finalAnswer = buildLocalReadableAnswer(route.getToolName(), toolResult);
                recordFinalStep(userId, traceId, stepOrder, userMessage, finalAnswer);
                agentTraceService.finishSuccess(userId, traceId, finalAnswer, elapsedMillis(traceStart));

                AgentResponse response = new AgentResponse(finalAnswer, true, route.getToolName(), traceId);
                response.setRiskLevel(riskLevel.name());
                return response;
            }

            log.info("no local platform tool matched, fallback to llm decision");

            long decisionStart = System.nanoTime();
            ToolCallDecision decision = decideToolCall(userMessage);
            agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                    "LLM", "toolDecision", userMessage, decision,
                    elapsedMillis(decisionStart), "SUCCESS", null);

            if (decision.getNeedTool() == null || !decision.getNeedTool()) {
                long llmStart = System.nanoTime();
                String answer = llmService.chat(
                        "你是一个 Java 后端和 AI 应用助手，请清晰、准确地回答用户问题。",
                        userMessage
                );
                agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                        "LLM", "directAnswer", userMessage, answer,
                        elapsedMillis(llmStart), "SUCCESS", null);
                recordFinalStep(userId, traceId, stepOrder, userMessage, answer);
                agentTraceService.finishSuccess(userId, traceId, answer, elapsedMillis(traceStart));

                return new AgentResponse(answer, false, null, traceId);
            }

            String toolName = decision.getToolName();
            ToolRiskLevel riskLevel = toolExecutorService.getRiskLevel(toolName);

            // DELETE 类：LLM 决策了删除工具 → 直接拒绝
            if (riskLevel.isForbidden()) {
                String rejectMsg = "该操作属于删除类危险操作，当前 Agent 不允许直接执行。请前往管理后台手动操作。";
                agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                        "SAFETY", "safetyCheck", userMessage, rejectMsg,
                        0L, "SUCCESS", null);
                recordFinalStep(userId, traceId, stepOrder, userMessage, rejectMsg);
                agentTraceService.finishSuccess(userId, traceId, rejectMsg, elapsedMillis(traceStart));

                AgentResponse response = new AgentResponse(rejectMsg, false, null, traceId);
                response.setRiskLevel(riskLevel.name());
                return response;
            }

            // CREATE_TASK / DEPLOYMENT / DANGEROUS：需要二次确认
            if (riskLevel.isNeedConfirmation()) {
                return handleDangerousTool(userId, traceId, stepOrder, userMessage,
                        toolName, decision.getArguments(), riskLevel, traceStart);
            }

            // READ_ONLY / ANALYSIS：执行后 LLM 总结（原有逻辑不变）
            String toolResult = executeToolWithTrace(userId, traceId, stepOrder, userMessage,
                    toolName, decision.getArguments());

            long summarizeStart = System.nanoTime();
            String finalAnswer = summarizeToolResult(userMessage, toolName, toolResult);
            agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                    "LLM", "summarizeToolResult", Map.of("question", userMessage, "toolName", toolName),
                    finalAnswer, elapsedMillis(summarizeStart), "SUCCESS", null);
            recordFinalStep(userId, traceId, stepOrder, userMessage, finalAnswer);
            agentTraceService.finishSuccess(userId, traceId, finalAnswer, elapsedMillis(traceStart));

            AgentResponse response = new AgentResponse(finalAnswer, true, toolName, traceId);
            response.setRiskLevel(riskLevel.name());
            return response;

        } catch (Exception e) {
            agentTraceService.finishFailed(userId, traceId, e.getMessage(), elapsedMillis(traceStart));
            throw e;
        }
    }

    /**
     * 处理危险工具：创建待确认记录并返回 needConfirm=true。
     */
    private AgentResponse handleDangerousTool(Long userId, String traceId, int[] stepOrder,
                                               String userMessage, String toolName,
                                               Map<String, Object> arguments,
                                               ToolRiskLevel riskLevel, long traceStart) {
        log.warn("危险操作需要二次确认，toolName={}, riskLevel={}", toolName, riskLevel);

        String confirmToken = agentConfirmationService.createPending(
                userId, traceId, userMessage, toolName, arguments, riskLevel);

        String answer = "⚠️ 该操作【" + toolName + "】风险等级为 " + riskLevel.name()
                + "，需要二次确认后才能执行。\n\n"
                + "请使用以下 confirmToken 调用 POST /agent/confirm 确认执行，"
                + "或调用 POST /agent/confirm/cancel 取消操作。\n\n"
                + "confirmToken: " + confirmToken + "\n"
                + "有效期: 5 分钟";

        recordFinalStep(userId, traceId, stepOrder, userMessage, answer);
        agentTraceService.finishSuccess(userId, traceId, answer, elapsedMillis(traceStart));

        AgentResponse response = new AgentResponse(answer, true, toolName, traceId);
        response.setNeedConfirm(true);
        response.setConfirmToken(confirmToken);
        response.setRiskLevel(riskLevel.name());
        return response;
    }

    private String executeToolWithTrace(Long userId, String traceId, int[] stepOrder, String userMessage,
                                        String toolName, Map<String, Object> arguments) {
        long toolStart = System.nanoTime();

        try {
            String toolResult = toolExecutorService.execute(userId, toolName, arguments);
            String stepType = "ragSearch".equals(toolName) ? "RAG" : "TOOL";
            String stepName = "ragSearch".equals(toolName) ? "ragRetrieve" : toolName;
            agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                    stepType, stepName, arguments, toolResult,
                    elapsedMillis(toolStart), "SUCCESS", null);
            toolLogService.logSuccess(userId, userMessage, toolName, arguments, toolResult);
            return toolResult;
        } catch (Exception e) {
            String stepType = "ragSearch".equals(toolName) ? "RAG" : "TOOL";
            String stepName = "ragSearch".equals(toolName) ? "ragRetrieve" : toolName;
            agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                    stepType, stepName, arguments, null,
                    elapsedMillis(toolStart), "FAILED", e.getMessage());
            toolLogService.logFailure(userId, userMessage, toolName, arguments, e.getMessage());
            throw e;
        }
    }

    private void recordFinalStep(Long userId, String traceId, int[] stepOrder,
                                 String userMessage, String finalAnswer) {
        agentTraceService.recordStep(userId, traceId, stepOrder[0]++,
                "FINAL", "finalAnswer", userMessage, finalAnswer, 0L, "SUCCESS", null);
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private PlatformToolRoute tryRoutePlatformTool(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return PlatformToolRoute.notMatched();
        }

        String text = userMessage.trim();
        String lower = text.toLowerCase();
        Map<String, Object> arguments = new HashMap<>();

        // ==========================================
        // 危险操作关键词匹配（安全边界，优先级最高）
        // ==========================================

        // DELETE：删除操作 —— 直接拒绝，不创建确认
        if (containsAny(text, "删除模型", "删除版本", "删除文档", "删除任务", "删除数据", "移除模型", "移除版本")) {
            Long id = extractFirstLong(text);
            if (id != null) {
                arguments.put("id", id);
            }
            return PlatformToolRoute.matched("deleteModel", arguments, ToolRiskLevel.DELETE);
        }

        // DEPLOYMENT：重新部署/触发部署 —— 需要二次确认
        if (containsAny(text, "重新部署", "触发部署", "执行部署", "部署模型", "帮我部署")) {
            Long id = extractIdAfterKeywords(text, "模型", "部署");
            if (id != null) {
                arguments.put("modelId", id);
            }
            return PlatformToolRoute.matched("redeployModel", arguments, ToolRiskLevel.DEPLOYMENT);
        }

        // CREATE_TASK：触发批量推理 —— 需要二次确认
        if (containsAny(text, "触发批量推理", "执行批量推理", "开始批量推理", "启动批量推理",
                "触发一次批量推理", "跑一次批量推理")) {
            Long id = extractIdAfterKeywords(text, "模型", "推理");
            if (id != null) {
                arguments.put("modelId", id);
            }
            return PlatformToolRoute.matched("triggerBatchInference", arguments, ToolRiskLevel.CREATE_TASK);
        }

        // ===== READ_ONLY：查询 Agent Trace =====
        if (containsAny(text, "Agent Trace", "agent trace", "调用链路", "调用了哪些工具", "Agent 请求", "agent请求", "Agent 调用", "agent调用")) {
            String traceId = extractTraceId(text);
            if (traceId != null) {
                arguments.put("traceId", traceId);
            }
            if (containsAny(text, "失败")) {
                arguments.put("status", "FAILED");
            }
            arguments.put("limit", extractLimit(text));
            return PlatformToolRoute.matched("queryAgentTrace", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== ANALYSIS：对比模型版本 =====
        if (containsAny(text, "对比") && containsAny(text, "模型版本", "版本")) {
            java.util.List<Long> ids = extractAllLongs(text);
            if (ids.size() >= 2) {
                arguments.put("baseVersionId", ids.get(0));
                arguments.put("compareVersionId", ids.get(1));
            }
            return PlatformToolRoute.matched("compareModelVersions", arguments, ToolRiskLevel.ANALYSIS);
        }

        // ===== ANALYSIS：模型部署效果分析 =====
        if (containsAny(text, "整体部署效果", "最适合部署", "批量推理效果", "部署效果分析")
                && containsAny(text, "模型")) {
            Long id = extractIdAfterKeywords(text, "模型");
            if (id != null) {
                arguments.put("modelId", id);
            }
            return PlatformToolRoute.matched("analyzeModelPerformance", arguments, ToolRiskLevel.ANALYSIS);
        }

        // ===== ANALYSIS：生成模型报告 =====
        if (containsAny(text, "部署效果报告", "模型报告", "整体效果", "生成报告", "部署报告")) {
            Long id = extractIdAfterKeywords(text, "模型");
            if (id != null) {
                arguments.put("modelId", id);
            }
            return PlatformToolRoute.matched("generateModelReport", arguments, ToolRiskLevel.ANALYSIS);
        }

        // ===== READ_ONLY：统一任务列表 =====
        if (containsAny(text, "最近任务", "任务列表", "任务状态", "失败的任务", "失败任务", "有哪些任务", "最近有哪些任务")) {
            putTaskTypeIfPresent(text, arguments);
            if (containsAny(text, "失败")) {
                arguments.put("status", "FAILED");
            }
            arguments.put("limit", extractLimit(text));
            return PlatformToolRoute.matched("queryUnifiedTaskList", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== READ_ONLY：模型版本查询 =====
        if (containsAny(text, "模型版本", "版本列表", "查看模型", "有哪些版本", "的版本")
                && containsAny(text, "版本", "modelversion")) {
            Long id = extractIdAfterKeywords(text, "模型版本", "版本");
            if (containsAny(lower, "versionid", "modelversionid", "版本id", "模型版本id")
                    || startsWithAny(text, "模型版本", "版本")) {
                arguments.put("modelVersionId", id);
            } else {
                id = extractIdAfterKeywords(text, "模型");
                if (id == null) {
                    id = extractFirstLong(text);
                }
                arguments.put("modelId", id);
            }
            return PlatformToolRoute.matched("queryModelVersion", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== READ_ONLY：模型列表 =====
        if (containsAny(text, "模型列表", "当前模型", "查询模型", "模型资产", "我的模型")
                && !containsAny(text, "版本")) {
            return PlatformToolRoute.matched("queryModelList", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== READ_ONLY：转换任务查询 =====
        if (containsAny(text, "转换任务", "模型转换", "pth", "onnx", "hxnn", "conversion")) {
            if (containsAny(text, "状态怎么样", "什么状态", "任务状态")) {
                arguments.put("taskType", "CONVERSION");
                arguments.put("limit", extractLimit(text));
                return PlatformToolRoute.matched("queryUnifiedTaskList", arguments, ToolRiskLevel.READ_ONLY);
            }
            Long id = extractFirstLong(text);
            if (id != null && !containsAny(text, "最近", "若干", "列表", "条")) {
                arguments.put("taskId", id);
            } else {
                arguments.put("limit", extractLimit(text));
            }
            return PlatformToolRoute.matched("queryConversionTask", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== READ_ONLY：部署任务查询 =====
        if (containsAny(text, "部署任务", "单图推理", "deployment")) {
            if (containsAny(text, "状态怎么样", "什么状态", "任务状态")) {
                arguments.put("taskType", "DEPLOYMENT");
                arguments.put("limit", extractLimit(text));
                return PlatformToolRoute.matched("queryUnifiedTaskList", arguments, ToolRiskLevel.READ_ONLY);
            }
            Long id = extractFirstLong(text);
            if (id != null && !containsAny(text, "最近", "若干", "列表", "报告")) {
                arguments.put("taskId", id);
            } else {
                arguments.put("limit", extractLimit(text));
            }
            return PlatformToolRoute.matched("queryDeploymentTask", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== READ_ONLY：批量推理查询 =====
        if (containsAny(text, "批量推理", "批量任务", "批量结果", "批量推理结果", "batch")) {
            if (containsAny(text, "状态怎么样", "什么状态", "任务状态")) {
                arguments.put("taskType", "BATCH_INFERENCE");
                arguments.put("limit", extractLimit(text));
                return PlatformToolRoute.matched("queryUnifiedTaskList", arguments, ToolRiskLevel.READ_ONLY);
            }
            Long id = extractIdAfterKeywords(text, "批量推理", "批量任务");
            if (id != null && !containsAny(text, "最近", "若干", "列表", "结果")) {
                arguments.put("taskId", id);
            } else if (id != null && containsAny(text, "查看")) {
                arguments.put("taskId", id);
            } else {
                arguments.put("limit", extractLimit(text));
            }
            return PlatformToolRoute.matched("queryBatchInferenceTask", arguments, ToolRiskLevel.READ_ONLY);
        }

        // ===== READ_ONLY：压缩实验查询 =====
        if (containsAny(text, "压缩实验", "剪枝实验", "量化实验", "剪枝", "量化", "压缩效果", "compression")) {
            if (containsAny(text, "状态怎么样", "什么状态", "任务状态")) {
                arguments.put("taskType", "COMPRESSION");
                arguments.put("limit", extractLimit(text));
                return PlatformToolRoute.matched("queryUnifiedTaskList", arguments, ToolRiskLevel.READ_ONLY);
            }
            Long id = extractIdAfterKeywords(text, "压缩实验", "实验");
            if (id != null && !containsAny(text, "最近", "若干", "列表")) {
                arguments.put("experimentId", id);
            } else {
                arguments.put("limit", extractLimit(text));
            }
            return PlatformToolRoute.matched("queryCompressionExperiment", arguments, ToolRiskLevel.READ_ONLY);
        }

        return PlatformToolRoute.notMatched();
    }

    private ToolCallDecision decideToolCall(String userMessage) {
        String systemPrompt = """
                你是一个工具调用决策器。
                你只能根据用户问题判断是否需要调用工具。
                你必须只输出 JSON，不要输出解释、Markdown 或代码块。
                """;

        String userPrompt = """
                当前可用工具如下：

                1. listDocuments
                作用：查询当前登录用户上传过哪些知识库文档。
                参数：{}

                2. getDocumentDetail
                作用：查看某个文档的详情和切片内容。
                参数：{"documentId": 文档ID}

                3. ragSearch
                作用：根据用户问题，从当前用户上传的知识库文档中检索相关片段。
                参数：{"question": "需要检索的问题"}

                4. analyzeSarImage
                作用：分析 SAR 图像中的目标类别、置信度和耗时。
                参数：{"imageName": "图像文件名"}

                5. queryModelList
                作用：查询当前用户模型资产列表。
                参数：{}

                6. queryModelVersion
                作用：按 modelId 查询版本列表，或按 modelVersionId 查询版本详情。
                参数：{"modelId": 1} 或 {"modelVersionId": 1}

                7. queryConversionTask
                作用：查询模型转换任务详情或最近若干条。
                参数：{"taskId": 1} 或 {"limit": 5}

                8. queryDeploymentTask
                作用：查询单图部署/推理任务详情或最近若干条。
                参数：{"taskId": 1} 或 {"limit": 5}

                9. queryBatchInferenceTask
                作用：查询批量推理任务详情或最近若干条。
                参数：{"taskId": 1} 或 {"limit": 5}

                10. queryCompressionExperiment
                作用：查询压缩实验详情或最近若干条。
                参数：{"experimentId": 1} 或 {"limit": 5}

                11. generateModelReport
                作用：基于已有模型、转换、部署、批量推理和压缩实验数据生成结构化报告数据。
                参数：{"modelId": 1}，modelId 可省略。

                12. queryUnifiedTaskList
                作用：查询统一任务列表，包括模型转换、部署、批量推理和压缩实验。
                参数：{"taskType": "CONVERSION", "status": "FAILED", "limit": 5}，taskType/status 可省略。

                13. queryAgentTrace
                作用：查询 Agent 请求调用链路，可查最近 Trace 或指定 traceId 详情。
                参数：{"traceId": "xxx"} 或 {"status": "FAILED", "limit": 5}

                14. compareModelVersions
                作用：对比两个模型版本的模型大小、批量推理延迟、置信度、成功率和结论。
                参数：{"baseVersionId": 3, "compareVersionId": 4}

                15. analyzeModelPerformance
                作用：分析某个模型的整体部署效果并推荐版本。
                参数：{"modelId": 2}

                安全规则：
                - 只能选择上面的只读或已有安全工具。
                - 不允许创建、删除、修改、转换、部署或执行推理。
                - toolName 必须严格等于上面列出的工具名之一。

                如果需要调用工具，返回：
                {"needTool": true, "toolName": "工具名", "arguments": {}}

                如果不需要调用工具，返回：
                {"needTool": false, "toolName": null, "arguments": {}}

                用户问题：
                %s
                """.formatted(userMessage);

        String json = llmService.chat(systemPrompt, userPrompt);
        String cleanedJson = cleanJson(json);

        try {
            return objectMapper.readValue(cleanedJson, ToolCallDecision.class);
        } catch (Exception e) {
            throw new BusinessException("工具调用决策解析失败：" + cleanedJson);
        }
    }

    private String summarizeToolResult(String userMessage, String toolName, String toolResult) {
        String systemPrompt = """
                你是一个 AI 应用助手。
                你需要根据后端工具返回的真实结果回答用户。
                不要编造工具结果中不存在的信息。
                """;

        String userPrompt = """
                用户问题：
                %s

                调用的工具：
                %s

                工具返回结果：
                %s

                回答要求：
                1. 基于工具结果自然回答，不要输出大段 JSON。
                2. 如果没有数据，明确说明当前用户暂无对应数据。
                3. 如果是报告类工具，请按模型、版本、转换、推理、压缩实验和结论简洁组织。
                4. 不要编造工具结果之外的信息。
                """.formatted(userMessage, toolName, toolResult);

        return llmService.chat(systemPrompt, userPrompt);
    }

    private ToolCallDecision toolDecision(String toolName, Map<String, Object> arguments) {
        ToolCallDecision decision = new ToolCallDecision();
        decision.setNeedTool(true);
        decision.setToolName(toolName);
        decision.setArguments(arguments);
        return decision;
    }

    private String buildLocalReadableAnswer(String toolName, String toolResult) {
        try {
            JsonNode root = objectMapper.readTree(toolResult);

            if ("queryModelList".equals(toolName) && root.isArray()) {
                StringBuilder answer = new StringBuilder("查询到你当前有 ")
                        .append(root.size())
                        .append(" 个模型");
                if (root.size() > 0) {
                    answer.append("：");
                    for (JsonNode item : root) {
                        answer.append("模型 ")
                                .append(item.path("id").asText())
                                .append(" ")
                                .append(item.path("name").asText(""))
                                .append("；");
                    }
                } else {
                    answer.append("。");
                }
                return answer.toString();
            }

            if ("queryBatchInferenceTask".equals(toolName)) {
                JsonNode item = root.isArray() && root.size() > 0 ? root.get(0) : root;
                if (item != null && item.isObject()) {
                    return "批量推理共 "
                            + item.path("totalCount").asText("未知")
                            + " 张图片，成功 "
                            + item.path("successCount").asText("未知")
                            + " 张，失败 "
                            + item.path("failedCount").asText("未知")
                            + " 张，平均延迟 "
                            + item.path("avgLatencyMs").asText("未知")
                            + "ms，状态 "
                            + item.path("status").asText("未知")
                            + "。";
                }
            }

            if ("queryCompressionExperiment".equals(toolName)) {
                JsonNode item = root.isArray() && root.size() > 0 ? root.get(0) : root;
                if (item != null && item.isObject()) {
                    if (item.path("compressionRate").isNull()
                            && item.path("accuracyDrop").isNull()
                            && item.path("latencySpeedup").isNull()) {
                        return "该压缩实验当前状态为 "
                                + item.path("status").asText("未知")
                                + "，尚未绑定完整的压缩模型或推理结果，所以暂时无法计算压缩率、精度下降和延迟提升。";
                    }

                    return "压缩实验状态为 "
                            + item.path("status").asText("未知")
                            + "，压缩率 "
                            + item.path("compressionRate").asText("未知")
                            + "，精度下降 "
                            + item.path("accuracyDrop").asText("未知")
                            + "，延迟加速比 "
                            + item.path("latencySpeedup").asText("未知")
                            + "。";
                }
            }

            if ("generateModelReport".equals(toolName) && root.isObject()) {
                return "已生成模型部署效果报告。"
                        + root.path("conclusion").asText("")
                        + "\n工具结果："
                        + toolResult;
            }

            if ("queryUnifiedTaskList".equals(toolName) && root.isArray()) {
                return "查询到最近 "
                        + root.size()
                        + " 条任务记录。\n工具结果："
                        + toolResult;
            }

            if ("queryAgentTrace".equals(toolName)) {
                return "已查询到 Agent Trace 调用链路。\n工具结果：" + toolResult;
            }

            if ("compareModelVersions".equals(toolName)) {
                return "已完成模型版本对比分析。\n工具结果：" + toolResult;
            }

            if ("analyzeModelPerformance".equals(toolName)) {
                return "已完成模型部署效果分析。\n工具结果：" + toolResult;
            }

            return "已查询到相关数据。\n工具结果：" + toolResult;
        } catch (Exception e) {
            return "已查询到相关数据。\n工具结果：" + toolResult;
        }
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null) {
            return false;
        }

        for (String keyword : keywords) {
            if (keyword != null && text.contains(keyword)) {
                return true;
            }
        }

        return false;
    }

    private boolean startsWithAny(String text, String... prefixes) {
        if (text == null) {
            return false;
        }

        String trimmed = text.trim();
        for (String prefix : prefixes) {
            if (prefix != null && trimmed.startsWith(prefix)) {
                return true;
            }
        }

        return false;
    }

    private Long extractIdAfterKeywords(String text, String... keywords) {
        if (text == null) {
            return null;
        }

        for (String keyword : keywords) {
            Pattern pattern = Pattern.compile(Pattern.quote(keyword) + "\\s*(\\d+)");
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                return Long.valueOf(matcher.group(1));
            }
        }

        return null;
    }

    private String extractTraceId(String text) {
        if (text == null) {
            return null;
        }

        Matcher matcher = Pattern.compile("(?i)traceId\\s*(?:为|=|:|：)?\\s*([a-zA-Z0-9_-]{8,64})").matcher(text);
        if (matcher.find()) {
            return matcher.group(1);
        }

        matcher = Pattern.compile("调用链路\\s*([a-zA-Z0-9_-]{8,64})").matcher(text);
        if (matcher.find()) {
            return matcher.group(1);
        }

        return null;
    }

    private void putTaskTypeIfPresent(String text, Map<String, Object> arguments) {
        if (containsAny(text, "模型转换", "转换任务", "pth", "onnx", "hxnn")) {
            arguments.put("taskType", "CONVERSION");
        } else if (containsAny(text, "部署", "单图推理")) {
            arguments.put("taskType", "DEPLOYMENT");
        } else if (containsAny(text, "批量推理", "批量任务", "批量结果")) {
            arguments.put("taskType", "BATCH_INFERENCE");
        } else if (containsAny(text, "压缩实验", "剪枝实验", "量化实验", "压缩")) {
            arguments.put("taskType", "COMPRESSION");
        }
    }

    private Long extractFirstLong(String text) {
        Matcher matcher = Pattern.compile("\\d+").matcher(text);

        if (!matcher.find()) {
            return null;
        }

        return Long.valueOf(matcher.group());
    }

    private java.util.List<Long> extractAllLongs(String text) {
        java.util.List<Long> values = new java.util.ArrayList<>();
        Matcher matcher = Pattern.compile("\\d+").matcher(text);

        while (matcher.find()) {
            values.add(Long.valueOf(matcher.group()));
        }

        return values;
    }

    private Integer extractLimit(String text) {
        if (containsAny(text, "最近一次", "最近1次", "最近一条", "最近1条")) {
            return 1;
        }

        Long value = extractFirstLong(text);

        if (value == null || value <= 0) {
            return 5;
        }

        return Math.min(value.intValue(), 20);
    }

    private String cleanJson(String text) {
        if (text == null) {
            return "";
        }

        return text
                .replace("```json", "")
                .replace("```", "")
                .trim();
    }

    private static class PlatformToolRoute {
        private final boolean matched;
        private final String toolName;
        private final Map<String, Object> arguments;
        private final ToolRiskLevel riskLevel;

        private PlatformToolRoute(boolean matched, String toolName, Map<String, Object> arguments,
                                   ToolRiskLevel riskLevel) {
            this.matched = matched;
            this.toolName = toolName;
            this.arguments = arguments;
            this.riskLevel = riskLevel;
        }

        private static PlatformToolRoute matched(String toolName, Map<String, Object> arguments,
                                                  ToolRiskLevel riskLevel) {
            return new PlatformToolRoute(true, toolName, arguments, riskLevel);
        }

        private static PlatformToolRoute notMatched() {
            return new PlatformToolRoute(false, null, new HashMap<>(), ToolRiskLevel.READ_ONLY);
        }

        private boolean isMatched() {
            return matched;
        }

        private String getToolName() {
            return toolName;
        }

        private Map<String, Object> getArguments() {
            return arguments;
        }

        private ToolRiskLevel getRiskLevel() {
            return riskLevel;
        }
    }
}
