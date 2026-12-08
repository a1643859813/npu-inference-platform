CREATE TABLE IF NOT EXISTS `task_outbox_message` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `event_key`       VARCHAR(160) NOT NULL COMMENT '全局唯一事件键',
    `exchange_name`   VARCHAR(128) NOT NULL COMMENT '目标交换机',
    `routing_key`     VARCHAR(128) NOT NULL COMMENT '路由键',
    `task_type`       VARCHAR(32)  NOT NULL COMMENT '任务类型：DEPLOYMENT/CONVERSION',
    `task_id`         BIGINT       NOT NULL COMMENT '业务任务 ID',
    `payload_json`    LONGTEXT     NOT NULL COMMENT '消息 JSON 载荷',
    `status`          VARCHAR(32)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/SENT/DEAD',
    `retry_count`     INT          NOT NULL DEFAULT 0 COMMENT '重试投递次数',
    `last_error`      TEXT         DEFAULT NULL COMMENT '最近投递错误',
    `next_retry_time` DATETIME     NOT NULL COMMENT '下次重试时间',
    `created_time`    DATETIME     NOT NULL COMMENT '创建时间',
    `sent_time`       DATETIME     DEFAULT NULL COMMENT '投递成功时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_outbox_event_key` (`event_key`),
    KEY `idx_task_outbox_status_next` (`status`, `next_retry_time`),
    KEY `idx_task_outbox_task` (`task_type`, `task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='异步任务本地事务消息表（Transactional Outbox）';
