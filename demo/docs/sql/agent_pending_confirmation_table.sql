-- =====================================================
-- Agent 危险操作确认机制 —— 建表语句
-- =====================================================
-- 作用：
--   当 Agent 识别到 CREATE_TASK / DEPLOYMENT / DANGEROUS
--   等级的工具调用时，不直接执行，而是创建一条待确认记录。
--   用户通过 /agent/confirm 接口确认后才真正执行。
-- =====================================================

CREATE TABLE IF NOT EXISTS `agent_pending_confirmation` (
    `id`               BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '主键',
    `confirm_token`    VARCHAR(64)     NOT NULL                 COMMENT '确认令牌，UUID 无横线',
    `user_id`          BIGINT          NOT NULL                 COMMENT '所属用户 ID',
    `trace_id`         VARCHAR(64)     DEFAULT NULL             COMMENT '关联的 Agent Trace ID',
    `user_message`     VARCHAR(1024)   DEFAULT NULL             COMMENT '用户原始问题',
    `tool_name`        VARCHAR(128)    NOT NULL                 COMMENT '待执行的工具名称',
    `arguments_json`   TEXT            DEFAULT NULL             COMMENT '工具参数 JSON',
    `risk_level`       VARCHAR(32)     NOT NULL                 COMMENT '风险等级：READ_ONLY/ANALYSIS/CREATE_TASK/DEPLOYMENT/DELETE/DANGEROUS',
    `status`           VARCHAR(16)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/CONFIRMED/CANCELED/EXPIRED',
    `created_time`     DATETIME        NOT NULL                 COMMENT '创建时间',
    `confirmed_time`   DATETIME        DEFAULT NULL             COMMENT '确认/取消时间',
    `expire_time`      DATETIME        NOT NULL                 COMMENT '过期时间（创建后 5 分钟）',
    `execute_result`   MEDIUMTEXT      DEFAULT NULL             COMMENT '执行结果 JSON',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_confirm_token` (`confirm_token`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_trace_id` (`trace_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 危险操作待确认记录表';
