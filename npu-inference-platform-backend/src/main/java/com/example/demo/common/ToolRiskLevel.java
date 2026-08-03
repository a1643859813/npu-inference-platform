package com.example.demo.common;

/**
 * Agent 工具风险等级。
 *
 * 用于控制 Agent 工具调用的安全边界：
 * - READ_ONLY / ANALYSIS：直接执行
 * - CREATE_TASK / DEPLOYMENT：需要用户二次确认
 * - DELETE：Agent 禁止执行，必须去管理后台手动操作
 * - DANGEROUS：其他危险操作，需要确认
 */
public enum ToolRiskLevel {

    /**
     * 只读查询类 —— 可直接执行。
     */
    READ_ONLY,

    /**
     * 分析报告类 —— 可直接执行。
     */
    ANALYSIS,

    /**
     * 创建任务类 —— 需要二次确认。
     */
    CREATE_TASK,

    /**
     * 部署 / 推理执行类 —— 需要二次确认。
     */
    DEPLOYMENT,

    /**
     * 删除类 —— Agent 禁止执行。
     */
    DELETE,

    /**
     * 其他危险操作 —— 需要二次确认。
     */
    DANGEROUS;

    /**
     * 是否可以直接执行（不需要确认）。
     */
    public boolean isDirectExecutable() {
        return this == READ_ONLY || this == ANALYSIS;
    }

    /**
     * 是否需要二次确认。
     */
    public boolean isNeedConfirmation() {
        return this == CREATE_TASK || this == DEPLOYMENT || this == DANGEROUS;
    }

    /**
     * 是否为禁止操作（Agent 不允许执行）。
     */
    public boolean isForbidden() {
        return this == DELETE;
    }
}
