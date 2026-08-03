package com.example.demo.agent.tool;

import com.example.demo.agent.vo.DiagnosisResultVO;
import com.example.demo.vo.DeploymentTaskVO;
import com.example.demo.vo.SourceVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class NpuDiagnosisAgentTool {

    private final DeploymentTaskAgentTool deploymentTaskAgentTool;
    private final RagAgentTool ragAgentTool;

    public NpuDiagnosisAgentTool(DeploymentTaskAgentTool deploymentTaskAgentTool,
                                 RagAgentTool ragAgentTool) {
        this.deploymentTaskAgentTool = deploymentTaskAgentTool;
        this.ragAgentTool = ragAgentTool;
    }

    public DiagnosisResultVO diagnoseByErrorMessage(Long userId, String errorMessage) {
        List<SourceVO> sources = ragAgentTool.searchKnowledge(userId, errorMessage == null ? "NPU 部署失败" : errorMessage);
        return buildDiagnosis(errorMessage, null, sources);
    }

    public DiagnosisResultVO diagnoseDeploymentTask(Long userId, Long deploymentTaskId) {
        DeploymentTaskVO task = deploymentTaskAgentTool.getDeploymentTaskDetail(userId, deploymentTaskId);
        String query = buildQuery(task);
        List<SourceVO> sources = ragAgentTool.searchKnowledge(userId, query);
        return buildDiagnosis(task.getErrorMessage(), task, sources);
    }

    public DiagnosisResultVO diagnoseLatestFailedTask(Long userId) {
        DeploymentTaskVO task = deploymentTaskAgentTool.listFailedDeploymentTasks(userId).stream()
                .max(Comparator.comparing(DeploymentTaskVO::getCreatedTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);
        if (task == null) {
            return buildDiagnosis("当前没有失败的部署任务", null, List.of());
        }
        return diagnoseDeploymentTask(userId, task.getId());
    }

    private String buildQuery(DeploymentTaskVO task) {
        if (task == null) {
            return "NPU 部署失败";
        }
        return String.join(" ",
                nullToEmpty(task.getErrorMessage()),
                nullToEmpty(task.getStderr()),
                nullToEmpty(task.getStdout()),
                nullToEmpty(task.getInferCommand()));
    }

    private DiagnosisResultVO buildDiagnosis(String errorMessage, Object taskLog, List<SourceVO> sources) {
        DiagnosisResultVO result = new DiagnosisResultVO();
        result.setErrorMessage(errorMessage);
        result.setTaskLog(taskLog);
        result.setRagSources(sources);
        List<String> reasons = new ArrayList<>();
        reasons.add("模型格式或 NPU core 配置不匹配，例如 HXNN 不是目标板支持的 preBuild 版本。");
        reasons.add("板端运行依赖或 LD_LIBRARY_PATH 配置不完整。");
        reasons.add("远程路径、文件权限或 ELF 执行权限异常。");
        reasons.add("输入图片解码失败或输入目录内容不符合推理程序要求。");
        result.setPossibleReasons(reasons);
        result.setSuggestions(List.of(
                "先检查任务 stderr/stdout 中的首个报错点。",
                "确认 HXNN、ELF 和输入文件已通过 SFTP 上传到板端预期路径。",
                "确认已执行 chmod，并设置 NNA driver 相关 LD_LIBRARY_PATH。",
                "结合知识库检索结果检查板端 SDK、core 数量和模型 preBuild 配置。"
        ));
        return result;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
