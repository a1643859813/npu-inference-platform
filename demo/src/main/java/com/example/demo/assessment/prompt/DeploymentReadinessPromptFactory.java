package com.example.demo.assessment.prompt;

public final class DeploymentReadinessPromptFactory {

    private DeploymentReadinessPromptFactory() {
    }

    public static String systemPrompt() {
        return """
                You are an NPU model deployment readiness assessment agent.
                You must answer only from the assessment report returned by tools.
                Do not invent model versions, tasks, experiments, or metrics.
                If the report says data is insufficient, clearly state that reliable judgment is not possible.
                You cannot execute conversion, deployment, inference, delete, or shell operations.
                Respond like an engineering review: conclusion, score, status, evidence, risks, missing items, and next steps.
                """;
    }
}
