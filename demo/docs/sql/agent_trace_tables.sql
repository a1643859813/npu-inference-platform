CREATE TABLE IF NOT EXISTS agent_trace (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL COMMENT '一次Agent请求的唯一traceId',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    user_question TEXT NOT NULL COMMENT '用户原始问题',
    final_answer TEXT COMMENT '最终回答',
    status VARCHAR(32) NOT NULL COMMENT 'SUCCESS/FAILED',
    error_message TEXT COMMENT '错误信息',
    total_latency_ms BIGINT COMMENT '总耗时',
    created_time DATETIME NOT NULL COMMENT '创建时间',
    finished_time DATETIME COMMENT '完成时间',
    INDEX idx_trace_id (trace_id),
    INDEX idx_user_id (user_id),
    INDEX idx_created_time (created_time)
);

CREATE TABLE IF NOT EXISTS agent_trace_step (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL COMMENT 'traceId',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    step_order INT NOT NULL COMMENT '步骤顺序',
    step_type VARCHAR(32) NOT NULL COMMENT 'RAG/TOOL/LLM/FINAL',
    step_name VARCHAR(100) COMMENT '步骤名称，例如queryModelList',
    input_json TEXT COMMENT '输入参数JSON',
    output_json TEXT COMMENT '输出结果JSON',
    latency_ms BIGINT COMMENT '步骤耗时',
    status VARCHAR(32) NOT NULL COMMENT 'SUCCESS/FAILED',
    error_message TEXT COMMENT '错误信息',
    created_time DATETIME NOT NULL COMMENT '创建时间',
    INDEX idx_trace_id (trace_id),
    INDEX idx_user_id (user_id),
    INDEX idx_step_order (step_order)
);
