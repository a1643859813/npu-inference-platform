package com.example.demo.agent.graph.node;

import com.example.demo.agent.enums.AgentIntent;
import com.example.demo.agent.graph.AgentGraphNode;
import com.example.demo.agent.state.AgentState;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SlotExtractNode implements AgentGraphNode {

    @Override
    public String name() {
        return "SlotExtractNode";
    }

    @Override
    public AgentState apply(AgentState state) {
        String text = state.getUserMessage() == null ? "" : state.getUserMessage();
        Map<String, Object> slots = new HashMap<>(state.getSlots());

        putExplicitId(slots, "modelVersionId", text, "modelVersionId");
        putExplicitId(slots, "modelId", text, "modelId");
        putExplicitId(slots, "conversionTaskId", text, "conversionTaskId");
        putExplicitId(slots, "deploymentTaskId", text, "deploymentTaskId");
        putExplicitId(slots, "batchTaskId", text, "batchTaskId");
        putExplicitId(slots, "experimentId", text, "experimentId");

        putId(slots, "modelVersionId", text, "模型版本", "版本");
        putId(slots, "modelId", text, "模型", "model");
        putId(slots, "conversionTaskId", text, "转换任务");
        putId(slots, "deploymentTaskId", text, "部署任务", "推理任务");
        putId(slots, "batchTaskId", text, "批量推理", "批量任务");
        putId(slots, "experimentId", text, "压缩实验", "实验");

        if (AgentIntent.DEPLOYMENT_READINESS_QUERY.name().equals(state.getIntent())) {
            putOrdinalVersion(slots, text);
        }

        if (text.contains("最近一次") || text.contains("最新")) {
            slots.put("latest", true);
        }
        if (text.contains("失败")) {
            slots.put("status", "FAILED");
        } else if (text.contains("成功")) {
            slots.put("status", "SUCCESS");
        }

        String errorMessage = extractAfter(text, "报错");
        if (errorMessage != null) {
            slots.put("errorMessage", errorMessage);
        }

        state.setSlots(slots);
        return state;
    }

    private void putExplicitId(Map<String, Object> slots, String key, String text, String name) {
        if (slots.containsKey(key)) {
            return;
        }
        Matcher matcher = Pattern.compile("(?i)" + Pattern.quote(name) + "\\s*=\\s*(\\d+)").matcher(text);
        if (matcher.find()) {
            slots.put(key, Long.valueOf(matcher.group(1)));
        }
    }

    private void putId(Map<String, Object> slots, String key, String text, String... prefixes) {
        if (slots.containsKey(key)) {
            return;
        }
        for (String prefix : prefixes) {
            Matcher matcher = Pattern.compile(Pattern.quote(prefix) + "\\s*(\\d+)").matcher(text);
            if (matcher.find()) {
                slots.put(key, Long.valueOf(matcher.group(1)));
                return;
            }
        }
    }

    private void putOrdinalVersion(Map<String, Object> slots, String text) {
        if (slots.containsKey("modelVersionId")) {
            return;
        }
        Matcher matcher = Pattern.compile("第\\s*(\\d+)\\s*个?\\s*模型版本").matcher(text);
        if (matcher.find()) {
            slots.put("modelVersionId", Long.valueOf(matcher.group(1)));
        }
    }

    private String extractAfter(String text, String keyword) {
        int index = text.indexOf(keyword);
        if (index < 0) {
            return null;
        }
        String value = text.substring(index + keyword.length()).trim();
        return value.isBlank() ? null : value;
    }
}
