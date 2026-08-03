package com.example.demo.agent.graph.node;

import com.example.demo.agent.enums.AgentIntent;
import com.example.demo.agent.graph.AgentGraphNode;
import com.example.demo.agent.state.AgentState;
import org.springframework.stereotype.Component;

@Component
public class IntentRouterNode implements AgentGraphNode {

    @Override
    public String name() {
        return "IntentRouterNode";
    }

    @Override
    public AgentState apply(AgentState state) {
        String text = state.getUserMessage() == null ? "" : state.getUserMessage().toLowerCase();

        if (contains(text, "执行", "触发", "删除", "部署一个", "重新部署", "跑一次", "批量推理一次")) {
            state.setIntent(AgentIntent.UNSUPPORTED_ACTION.name());
        } else if (contains(text,
                "能不能部署", "是否可以部署", "可部署吗", "可以部署吗", "是否建议上线", "建议上线",
                "部署条件", "准入评估", "部署评估", "部署风险", "是否满足部署", "满足部署",
                "能不能上板", "是否能上板", "能上板吗", "上板",
                "readiness", "deployment readiness", "can deploy", "go online")) {
            state.setIntent(AgentIntent.DEPLOYMENT_READINESS_QUERY.name());
        } else if (contains(text, "失败", "报错", "stderr", "stdout", "部署失败", "原因", "怎么解决")) {
            state.setIntent(AgentIntent.DIAGNOSIS_QUERY.name());
        } else if (contains(text, "批量推理", "batch", "多张图片", "平均延迟")) {
            state.setIntent(AgentIntent.BATCH_INFERENCE_QUERY.name());
        } else if (contains(text, "压缩实验", "剪枝", "量化", "压缩率", "精度下降")) {
            state.setIntent(AgentIntent.COMPRESSION_EXPERIMENT_QUERY.name());
        } else if (contains(text, "模型版本", "hxnn", "onnx", "pth", "版本")) {
            state.setIntent(AgentIntent.MODEL_VERSION_QUERY.name());
        } else if (contains(text, "模型转换", "pth转onnx", "onnx转hxnn", "转换任务")) {
            state.setIntent(AgentIntent.CONVERSION_TASK_QUERY.name());
        } else if (contains(text, "部署任务", "推理任务", "单图推理")) {
            state.setIntent(AgentIntent.DEPLOYMENT_TASK_QUERY.name());
        } else if (contains(text, "模型资产", "模型列表", "我的模型", "有哪些模型", "查询模型")) {
            state.setIntent(AgentIntent.MODEL_QUERY.name());
        } else if (contains(text, "知识库", "文档", "rag")) {
            state.setIntent(AgentIntent.RAG_QUERY.name());
        } else {
            state.setIntent(AgentIntent.GENERAL_CHAT.name());
        }

        return state;
    }

    private boolean contains(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}
