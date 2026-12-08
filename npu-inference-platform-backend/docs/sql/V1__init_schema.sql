-- =====================================================
-- NPU 推理平台 —— MySQL 8.0 初始化建表脚本
-- =====================================================
-- 说明：
--   1. 本脚本覆盖 com.example.demo.entity 下全部 18 个实体对应的表。
--   2. 全部使用 CREATE TABLE IF NOT EXISTS，索引内联在建表语句中，
--      可重复执行且不会因索引已存在而报错（幂等）。
--   3. 字符集统一为 utf8mb4 / utf8mb4_unicode_ci，存储引擎统一为 InnoDB。
--   4. 字段名采用下划线命名，与 MyBatis-Plus 默认的驼峰映射保持一致。
-- =====================================================

-- -----------------------------------------------------
-- 1. 用户表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    `id`        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `name`      VARCHAR(50)  NOT NULL COMMENT '用户名（登录账号）',
    `role`      VARCHAR(32)  NOT NULL COMMENT '用户角色：ADMIN/USER',
    `email`     VARCHAR(128) NOT NULL COMMENT '邮箱地址',
    `password`  VARCHAR(128) NOT NULL COMMENT '登录密码',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_name` (`name`),
    KEY `idx_user_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- -----------------------------------------------------
-- 2. 模型资产表（一条记录代表一个模型项目）
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `model_asset` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`      BIGINT        NOT NULL COMMENT '所属用户 ID',
    `name`         VARCHAR(128)  NOT NULL COMMENT '模型名称',
    `task_type`    VARCHAR(64)   NOT NULL COMMENT '任务类型：SAR_CLASSIFICATION/IR_CLASSIFICATION/FUSION_DETECTION',
    `description`  VARCHAR(1000) DEFAULT NULL COMMENT '模型描述',
    `created_time` DATETIME      NOT NULL COMMENT '创建时间',
    `updated_time` DATETIME      DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_model_asset_user_id` (`user_id`),
    KEY `idx_model_asset_task_type` (`task_type`),
    KEY `idx_model_asset_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型资产表';

-- -----------------------------------------------------
-- 3. 模型版本表（一条记录代表一个具体模型文件版本）
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `model_version` (
    `id`                 BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `model_id`           BIGINT        NOT NULL COMMENT '所属模型 ID',
    `user_id`            BIGINT        NOT NULL COMMENT '所属用户 ID',
    `version_name`       VARCHAR(100)  NOT NULL COMMENT '版本名称，例如 v1-pth/v2-onnx/v3-hxnn',
    `format`             VARCHAR(50)   NOT NULL COMMENT '模型格式：PTH/ONNX/HXNN/PRUNED/QUANTIZED',
    `original_filename`  VARCHAR(255)  DEFAULT NULL COMMENT '上传时的原始文件名',
    `file_path`          VARCHAR(512)  DEFAULT NULL COMMENT '文件相对路径',
    `file_sha256`        VARCHAR(64)   DEFAULT NULL COMMENT '模型文件 SHA-256 内容指纹',
    `storage_object_key` VARCHAR(512)  DEFAULT NULL COMMENT 'MinIO 内容寻址对象键',
    `file_size`          BIGINT        DEFAULT NULL COMMENT '文件大小（字节）',
    `accuracy`           DECIMAL(12, 6) DEFAULT NULL COMMENT '模型精度',
    `status`             VARCHAR(32)   NOT NULL COMMENT '状态：UPLOADED/CONVERTED/DEPLOYED/FAILED',
    `created_time`       DATETIME      NOT NULL COMMENT '创建时间',
    `updated_time`       DATETIME      DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_model_version_user_id` (`user_id`),
    KEY `idx_model_version_model_id` (`model_id`),
    KEY `idx_model_version_model_status` (`model_id`, `status`),
    KEY `idx_model_version_sha256` (`file_sha256`),
    KEY `idx_model_version_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型版本表';

-- -----------------------------------------------------
-- 4. AI 对话消息表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `chat_message` (
    `id`           BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`      BIGINT   NOT NULL COMMENT '所属用户 ID',
    `question`     TEXT     DEFAULT NULL COMMENT '用户问题',
    `answer`       LONGTEXT DEFAULT NULL COMMENT 'AI 回答',
    `created_time` DATETIME NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_chat_message_user_id` (`user_id`),
    KEY `idx_chat_message_user_created` (`user_id`, `created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 对话消息表';

-- -----------------------------------------------------
-- 5. RAG 会话表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `rag_conversation` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`      BIGINT       NOT NULL COMMENT '所属用户 ID',
    `title`        VARCHAR(255) DEFAULT NULL COMMENT '会话标题',
    `created_time` DATETIME     NOT NULL COMMENT '创建时间',
    `updated_time` DATETIME     DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_rag_conversation_user_id` (`user_id`),
    KEY `idx_rag_conversation_user_updated` (`user_id`, `updated_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='RAG 会话表';

-- -----------------------------------------------------
-- 6. RAG 消息表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `rag_message` (
    `id`              BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `conversation_id` BIGINT   NOT NULL COMMENT '所属会话 ID',
    `user_id`         BIGINT   NOT NULL COMMENT '所属用户 ID',
    `role`            VARCHAR(32) NOT NULL COMMENT '角色：user/assistant',
    `content`         LONGTEXT DEFAULT NULL COMMENT '消息内容',
    `created_time`    DATETIME NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_rag_message_conversation_id` (`conversation_id`),
    KEY `idx_rag_message_user_id` (`user_id`),
    KEY `idx_rag_message_conversation_created` (`conversation_id`, `created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='RAG 消息表';

-- -----------------------------------------------------
-- 7. 知识库文档表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `knowledge_document` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`      BIGINT       NOT NULL COMMENT '所属用户 ID',
    `title`        VARCHAR(255) NOT NULL COMMENT '文档标题',
    `created_time` DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_knowledge_document_user_id` (`user_id`),
    KEY `idx_knowledge_document_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库文档表';

-- -----------------------------------------------------
-- 8. 知识库分块表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `knowledge_chunk` (
    `id`                     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `document_id`            BIGINT       NOT NULL COMMENT '所属文档 ID',
    `user_id`                BIGINT       NOT NULL COMMENT '所属用户 ID',
    `content`                TEXT         DEFAULT NULL COMMENT '分块文本内容',
    `created_time`           DATETIME     NOT NULL COMMENT '创建时间',
    `embedding_json`         LONGTEXT     DEFAULT NULL COMMENT '向量 JSON',
    `embedding_model`        VARCHAR(100) DEFAULT NULL COMMENT '向量化模型名称',
    `embedding_updated_time` DATETIME     DEFAULT NULL COMMENT '向量更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_knowledge_chunk_document_id` (`document_id`),
    KEY `idx_knowledge_chunk_user_id` (`user_id`),
    KEY `idx_knowledge_chunk_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库分块表';

-- -----------------------------------------------------
-- 9. NPU 部署 / 推理任务表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `deployment_task` (
    `id`                 BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`            BIGINT         NOT NULL COMMENT '所属用户 ID',
    `model_id`           BIGINT         DEFAULT NULL COMMENT '模型 ID',
    `model_version_id`   BIGINT         DEFAULT NULL COMMENT '模型版本 ID',
    `task_name`          VARCHAR(255)   DEFAULT NULL COMMENT '任务名称',
    `input_filename`     VARCHAR(255)   DEFAULT NULL COMMENT '输入文件名',
    `remote_input_path`  VARCHAR(512)   DEFAULT NULL COMMENT '远程输入路径',
    `remote_output_path` VARCHAR(512)   DEFAULT NULL COMMENT '远程输出路径',
    `remote_model_path`  VARCHAR(512)   DEFAULT NULL COMMENT '远程模型路径',
    `infer_command`      TEXT           DEFAULT NULL COMMENT '实际执行的推理命令',
    `target`             VARCHAR(128)   DEFAULT NULL COMMENT '推理结果标签',
    `confidence`         DECIMAL(18, 12) DEFAULT NULL COMMENT '置信度',
    `latency_ms`         DECIMAL(12, 3) DEFAULT NULL COMMENT '推理耗时（毫秒）',
    `npu_model_version`  VARCHAR(100)   DEFAULT NULL COMMENT 'NPU 模型版本标识',
    `result_json`        LONGTEXT       DEFAULT NULL COMMENT '推理结果 JSON',
    `stdout`             LONGTEXT       DEFAULT NULL COMMENT '标准输出',
    `stderr`             LONGTEXT       DEFAULT NULL COMMENT '标准错误',
    `status`             VARCHAR(32)    NOT NULL COMMENT '状态：CREATED/RUNNING/SUCCESS/FAILED',
    `error_message`      TEXT           DEFAULT NULL COMMENT '错误信息',
    `created_time`       DATETIME       NOT NULL COMMENT '创建时间',
    `started_time`       DATETIME       DEFAULT NULL COMMENT '开始时间',
    `finished_time`      DATETIME       DEFAULT NULL COMMENT '完成时间',
    PRIMARY KEY (`id`),
    KEY `idx_deployment_task_user_id` (`user_id`),
    KEY `idx_deployment_task_model_id` (`model_id`),
    KEY `idx_deployment_task_model_version_id` (`model_version_id`),
    KEY `idx_deployment_task_status` (`status`),
    KEY `idx_deployment_task_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='NPU 部署 / 推理任务表';

-- -----------------------------------------------------
-- 10. 批量推理任务表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `batch_inference_task` (
    `id`                 BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`            BIGINT         NOT NULL COMMENT '所属用户 ID',
    `model_id`           BIGINT         NOT NULL COMMENT '模型 ID',
    `model_version_id`   BIGINT         NOT NULL COMMENT '模型版本 ID',
    `task_name`          VARCHAR(255)   DEFAULT NULL COMMENT '任务名称',
    `total_count`        INT            NOT NULL DEFAULT 0 COMMENT '样本总数',
    `success_count`      INT            NOT NULL DEFAULT 0 COMMENT '成功数',
    `failed_count`       INT            NOT NULL DEFAULT 0 COMMENT '失败数',
    `avg_latency_ms`     DECIMAL(12, 3) DEFAULT NULL COMMENT '平均耗时（毫秒）',
    `remote_model_path`  VARCHAR(512)   DEFAULT NULL COMMENT '远程模型路径',
    `remote_input_dir`   VARCHAR(512)   DEFAULT NULL COMMENT '远程输入目录',
    `remote_output_path` VARCHAR(512)   DEFAULT NULL COMMENT '远程输出路径',
    `infer_command`      TEXT           DEFAULT NULL COMMENT '实际执行的推理命令',
    `result_json`        LONGTEXT       DEFAULT NULL COMMENT '批量结果摘要 JSON',
    `stdout`             LONGTEXT       DEFAULT NULL COMMENT '标准输出',
    `stderr`             LONGTEXT       DEFAULT NULL COMMENT '标准错误',
    `status`             VARCHAR(32)    NOT NULL COMMENT '状态：CREATED/RUNNING/SUCCESS/FAILED',
    `error_message`      TEXT           DEFAULT NULL COMMENT '错误信息',
    `created_time`       DATETIME       NOT NULL COMMENT '创建时间',
    `started_time`       DATETIME       DEFAULT NULL COMMENT '开始时间',
    `finished_time`      DATETIME       DEFAULT NULL COMMENT '完成时间',
    PRIMARY KEY (`id`),
    KEY `idx_batch_inference_task_user_id` (`user_id`),
    KEY `idx_batch_inference_task_model_id` (`model_id`),
    KEY `idx_batch_inference_task_model_version_id` (`model_version_id`),
    KEY `idx_batch_inference_task_status` (`status`),
    KEY `idx_batch_inference_task_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='批量推理任务表';

-- -----------------------------------------------------
-- 11. 批量推理明细表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `batch_inference_item` (
    `id`             BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `batch_task_id`  BIGINT         NOT NULL COMMENT '所属批量任务 ID',
    `user_id`        BIGINT         NOT NULL COMMENT '所属用户 ID',
    `input_filename` VARCHAR(255)   NOT NULL COMMENT '输入文件名',
    `target`         VARCHAR(128)   DEFAULT NULL COMMENT '预测标签',
    `confidence`     DECIMAL(18, 12) DEFAULT NULL COMMENT '置信度',
    `latency_ms`     DECIMAL(12, 3) DEFAULT NULL COMMENT '单条推理耗时（毫秒）',
    `success`        TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '是否成功：1-成功，0-失败',
    `status`         VARCHAR(32)    NOT NULL COMMENT '状态',
    `error_message`  TEXT           DEFAULT NULL COMMENT '错误信息',
    `created_time`   DATETIME       NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_batch_inference_item_task_id` (`batch_task_id`),
    KEY `idx_batch_inference_item_user_id` (`user_id`),
    KEY `idx_batch_inference_item_task_status` (`batch_task_id`, `status`),
    KEY `idx_batch_inference_item_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='批量推理明细表';

-- -----------------------------------------------------
-- 12. 模型压缩实验表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `compression_experiment` (
    `id`                         BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`                    BIGINT         NOT NULL COMMENT '所属用户 ID',
    `experiment_name`            VARCHAR(255)   NOT NULL COMMENT '实验名称',
    `description`                TEXT           DEFAULT NULL COMMENT '实验描述',
    `base_model_version_id`      BIGINT         NOT NULL COMMENT '基准模型版本 ID',
    `compressed_model_version_id` BIGINT        DEFAULT NULL COMMENT '压缩后模型版本 ID',
    `before_batch_task_id`       BIGINT         DEFAULT NULL COMMENT '压缩前批量推理任务 ID',
    `after_batch_task_id`        BIGINT         DEFAULT NULL COMMENT '压缩后批量推理任务 ID',
    `method`                     VARCHAR(50)    NOT NULL COMMENT '压缩方法：PRUNING/QUANTIZATION/DISTILLATION/MIXED/OTHER',
    `prune_ratio`                DECIMAL(10, 6) DEFAULT NULL COMMENT '剪枝比例',
    `quant_type`                 VARCHAR(50)    DEFAULT NULL COMMENT '量化类型：FP32/FP16/INT8/INT4/NONE',
    `original_size_mb`           DECIMAL(12, 3) DEFAULT NULL COMMENT '原始模型大小（MB）',
    `compressed_size_mb`         DECIMAL(12, 3) DEFAULT NULL COMMENT '压缩后模型大小（MB）',
    `compression_rate`           DECIMAL(12, 6) DEFAULT NULL COMMENT '压缩倍率',
    `accuracy_before`            DECIMAL(12, 6) DEFAULT NULL COMMENT '压缩前精度',
    `accuracy_after`             DECIMAL(12, 6) DEFAULT NULL COMMENT '压缩后精度',
    `accuracy_drop`              DECIMAL(12, 6) DEFAULT NULL COMMENT '精度下降值',
    `latency_before_ms`          DECIMAL(12, 3) DEFAULT NULL COMMENT '压缩前平均耗时（毫秒）',
    `latency_after_ms`           DECIMAL(12, 3) DEFAULT NULL COMMENT '压缩后平均耗时（毫秒）',
    `latency_speedup`            DECIMAL(12, 6) DEFAULT NULL COMMENT '加速比',
    `status`                     VARCHAR(50)    NOT NULL COMMENT '状态：CREATED/RUNNING/COMPLETED/FAILED',
    `result_summary`             TEXT           DEFAULT NULL COMMENT '实验结果摘要',
    `error_message`              TEXT           DEFAULT NULL COMMENT '错误信息',
    `created_time`               DATETIME       NOT NULL COMMENT '创建时间',
    `updated_time`               DATETIME       NOT NULL COMMENT '更新时间',
    `finished_time`              DATETIME       DEFAULT NULL COMMENT '完成时间',
    PRIMARY KEY (`id`),
    KEY `idx_compression_experiment_user_id` (`user_id`),
    KEY `idx_compression_experiment_base_version` (`base_model_version_id`),
    KEY `idx_compression_experiment_compressed_version` (`compressed_model_version_id`),
    KEY `idx_compression_experiment_before_task` (`before_batch_task_id`),
    KEY `idx_compression_experiment_after_task` (`after_batch_task_id`),
    KEY `idx_compression_experiment_status` (`status`),
    KEY `idx_compression_experiment_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型压缩实验表';

-- -----------------------------------------------------
-- 13. 模型转换任务表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `model_conversion_task` (
    `id`                     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`                BIGINT       NOT NULL COMMENT '所属用户 ID',
    `model_id`               BIGINT       NOT NULL COMMENT '模型 ID',
    `source_model_version_id` BIGINT      NOT NULL COMMENT '源模型版本 ID',
    `output_model_version_id` BIGINT      DEFAULT NULL COMMENT '输出模型版本 ID',
    `task_name`              VARCHAR(255) NOT NULL COMMENT '任务名称',
    `conversion_type`        VARCHAR(50)  NOT NULL COMMENT '转换类型：PTH_TO_ONNX/ONNX_TO_HXNN/PTH_TO_HXNN',
    `source_format`          VARCHAR(50)  NOT NULL COMMENT '源模型格式',
    `target_format`          VARCHAR(50)  NOT NULL COMMENT '目标模型格式',
    `target_version_name`    VARCHAR(100) NOT NULL COMMENT '目标版本名称',
    `output_filename`        VARCHAR(255) NOT NULL COMMENT '输出文件名',
    `output_relative_path`   VARCHAR(500) DEFAULT NULL COMMENT '输出相对路径',
    `command_template`       TEXT         DEFAULT NULL COMMENT '命令模板',
    `actual_command`         TEXT         DEFAULT NULL COMMENT '实际执行命令',
    `working_dir`            VARCHAR(500) DEFAULT NULL COMMENT '工作目录',
    `exit_code`              INT          DEFAULT NULL COMMENT '进程退出码',
    `stdout`                 TEXT         DEFAULT NULL COMMENT '标准输出',
    `stderr`                 TEXT         DEFAULT NULL COMMENT '标准错误',
    `status`                 VARCHAR(50)  NOT NULL COMMENT '状态：CREATED/RUNNING/SUCCESS/FAILED',
    `error_message`          TEXT         DEFAULT NULL COMMENT '错误信息',
    `created_time`           DATETIME     NOT NULL COMMENT '创建时间',
    `started_time`           DATETIME     DEFAULT NULL COMMENT '开始时间',
    `finished_time`          DATETIME     DEFAULT NULL COMMENT '完成时间',
    `updated_time`           DATETIME     NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_model_conversion_task_user_id` (`user_id`),
    KEY `idx_model_conversion_task_model_id` (`model_id`),
    KEY `idx_model_conversion_task_source_version` (`source_model_version_id`),
    KEY `idx_model_conversion_task_output_version` (`output_model_version_id`),
    KEY `idx_model_conversion_task_status` (`status`),
    KEY `idx_model_conversion_task_type` (`conversion_type`),
    KEY `idx_model_conversion_task_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型转换任务表';

-- -----------------------------------------------------
-- 14. Agent 调用链路表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `agent_trace` (
    `id`               BIGINT     NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `trace_id`         VARCHAR(64) NOT NULL COMMENT '一次 Agent 请求的唯一 traceId',
    `user_id`          BIGINT     NOT NULL COMMENT '所属用户 ID',
    `user_question`    TEXT       DEFAULT NULL COMMENT '用户原始问题',
    `final_answer`     LONGTEXT   DEFAULT NULL COMMENT '最终回答',
    `status`           VARCHAR(32) NOT NULL COMMENT '状态：SUCCESS/FAILED',
    `error_message`    TEXT       DEFAULT NULL COMMENT '错误信息',
    `total_latency_ms` BIGINT     DEFAULT NULL COMMENT '总耗时（毫秒）',
    `created_time`     DATETIME   NOT NULL COMMENT '创建时间',
    `finished_time`    DATETIME   DEFAULT NULL COMMENT '完成时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_agent_trace_trace_id` (`trace_id`),
    KEY `idx_agent_trace_user_id` (`user_id`),
    KEY `idx_agent_trace_status` (`status`),
    KEY `idx_agent_trace_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 调用链路表';

-- -----------------------------------------------------
-- 15. Agent 调用链路步骤表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `agent_trace_step` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `trace_id`      VARCHAR(64)  NOT NULL COMMENT '所属 traceId',
    `user_id`       BIGINT       NOT NULL COMMENT '所属用户 ID',
    `step_order`    INT          NOT NULL COMMENT '步骤顺序',
    `step_type`     VARCHAR(32)  NOT NULL COMMENT '步骤类型：RAG/TOOL/LLM/FINAL',
    `step_name`     VARCHAR(100) DEFAULT NULL COMMENT '步骤名称',
    `input_json`    TEXT         DEFAULT NULL COMMENT '输入参数 JSON',
    `output_json`   TEXT         DEFAULT NULL COMMENT '输出结果 JSON',
    `latency_ms`    BIGINT       DEFAULT NULL COMMENT '步骤耗时（毫秒）',
    `status`        VARCHAR(32)  NOT NULL COMMENT '状态：SUCCESS/FAILED',
    `error_message` TEXT         DEFAULT NULL COMMENT '错误信息',
    `created_time`  DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_agent_trace_step_trace_id` (`trace_id`),
    KEY `idx_agent_trace_step_trace_order` (`trace_id`, `step_order`),
    KEY `idx_agent_trace_step_user_id` (`user_id`),
    KEY `idx_agent_trace_step_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 调用链路步骤表';

-- -----------------------------------------------------
-- 16. Agent 工具调用日志表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `agent_tool_log` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`        BIGINT       NOT NULL COMMENT '所属用户 ID',
    `user_message`   VARCHAR(1024) DEFAULT NULL COMMENT '用户消息',
    `tool_name`      VARCHAR(128) NOT NULL COMMENT '工具名称',
    `arguments_json` TEXT         DEFAULT NULL COMMENT '工具参数 JSON',
    `tool_result`    LONGTEXT     DEFAULT NULL COMMENT '工具执行结果',
    `success`        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否成功：1-成功，0-失败',
    `error_message`  TEXT         DEFAULT NULL COMMENT '错误信息',
    `created_time`   DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_agent_tool_log_user_id` (`user_id`),
    KEY `idx_agent_tool_log_tool_name` (`tool_name`),
    KEY `idx_agent_tool_log_user_created` (`user_id`, `created_time`),
    KEY `idx_agent_tool_log_success` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 工具调用日志表';

-- -----------------------------------------------------
-- 17. Agent 危险操作待确认表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `agent_pending_confirmation` (
    `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `confirm_token`  VARCHAR(64)   NOT NULL COMMENT '确认令牌（UUID 无横线）',
    `user_id`        BIGINT        NOT NULL COMMENT '所属用户 ID',
    `trace_id`       VARCHAR(64)   DEFAULT NULL COMMENT '关联的 Agent Trace ID',
    `user_message`   VARCHAR(1024) DEFAULT NULL COMMENT '用户原始问题',
    `tool_name`      VARCHAR(128)  NOT NULL COMMENT '待执行的工具名称',
    `arguments_json` TEXT          DEFAULT NULL COMMENT '工具参数 JSON',
    `risk_level`     VARCHAR(32)   NOT NULL COMMENT '风险等级：READ_ONLY/ANALYSIS/CREATE_TASK/DEPLOYMENT/DELETE/DANGEROUS',
    `status`         VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/CONFIRMED/CANCELED/EXPIRED',
    `created_time`   DATETIME      NOT NULL COMMENT '创建时间',
    `confirmed_time` DATETIME      DEFAULT NULL COMMENT '确认 / 取消时间',
    `expire_time`    DATETIME      NOT NULL COMMENT '过期时间',
    `execute_result` MEDIUMTEXT    DEFAULT NULL COMMENT '执行结果 JSON',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_agent_pending_confirmation_token` (`confirm_token`),
    KEY `idx_agent_pending_confirmation_user_id` (`user_id`),
    KEY `idx_agent_pending_confirmation_user_status` (`user_id`, `status`),
    KEY `idx_agent_pending_confirmation_trace_id` (`trace_id`),
    KEY `idx_agent_pending_confirmation_expire_time` (`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 危险操作待确认记录表';

-- -----------------------------------------------------
-- 18. 任务状态变更日志表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `task_status_log` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`      BIGINT       NOT NULL COMMENT '所属用户 ID',
    `task_type`    VARCHAR(32)  NOT NULL COMMENT '任务类型：DEPLOYMENT/BATCH_INFERENCE/CONVERSION/COMPRESSION',
    `task_id`      BIGINT       NOT NULL COMMENT '任务 ID',
    `from_status`  VARCHAR(32)  DEFAULT NULL COMMENT '变更前状态',
    `to_status`    VARCHAR(32)  NOT NULL COMMENT '变更后状态',
    `message`      VARCHAR(512) DEFAULT NULL COMMENT '状态变更说明',
    `created_time` DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_task_status_log_user_task` (`user_id`, `task_type`, `task_id`),
    KEY `idx_task_status_log_task` (`task_type`, `task_id`),
    KEY `idx_task_status_log_created_time` (`created_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='任务状态变更日志表';


-- 19. 部署就绪性评估表 (com.example.demo.assessment.entity.DeploymentReadinessAssessment)
CREATE TABLE IF NOT EXISTS deployment_readiness_assessment (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '评估ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    model_id BIGINT DEFAULT NULL COMMENT '模型ID',
    model_version_id BIGINT DEFAULT NULL COMMENT '模型版本ID',
    assessment_name VARCHAR(200) DEFAULT NULL COMMENT '评估名称',
    status VARCHAR(50) DEFAULT NULL COMMENT '就绪状态(READY/CAUTION/NOT_READY/UNKNOWN)',
    score DECIMAL(5,2) DEFAULT NULL COMMENT '评估分数(0-100)',
    conclusion TEXT COMMENT '评估结论',
    risk_summary TEXT COMMENT '风险摘要JSON',
    missing_items TEXT COMMENT '缺失项JSON',
    recommendations TEXT COMMENT '建议项JSON',
    evidence_json TEXT COMMENT '完整评估报告JSON',
    batch_task_id BIGINT DEFAULT NULL COMMENT '关联批量推理任务ID',
    deployment_task_id BIGINT DEFAULT NULL COMMENT '关联部署任务ID',
    compression_experiment_id BIGINT DEFAULT NULL COMMENT '关联压缩实验ID',
    created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id),
    KEY idx_model_id (model_id),
    KEY idx_model_version_id (model_version_id),
    KEY idx_status (status),
    KEY idx_created_time (created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='部署就绪性评估表';

-- -----------------------------------------------------
-- 20. Agent V1 结构化编排追踪表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `agent_v1_trace` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`         BIGINT       NOT NULL COMMENT '所属用户 ID',
    `conversation_id` VARCHAR(128) DEFAULT NULL COMMENT '会话 ID',
    `user_message`    TEXT         DEFAULT NULL COMMENT '用户消息',
    `intent`          VARCHAR(64)  DEFAULT NULL COMMENT '识别意图',
    `slots`           TEXT         DEFAULT NULL COMMENT '提取槽位 JSON',
    `tool_name`       VARCHAR(128) DEFAULT NULL COMMENT '调用工具名称',
    `tool_args`       TEXT         DEFAULT NULL COMMENT '工具参数 JSON',
    `tool_result`     LONGTEXT     DEFAULT NULL COMMENT '工具结果',
    `final_answer`    LONGTEXT     DEFAULT NULL COMMENT '最终回答',
    `status`          VARCHAR(32)  NOT NULL COMMENT '执行状态：SUCCESS/FAILED',
    `error_message`   TEXT         DEFAULT NULL COMMENT '错误信息',
    `latency_ms`      BIGINT       DEFAULT NULL COMMENT '总耗时（毫秒）',
    `created_time`    DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_agent_v1_trace_user_created` (`user_id`, `created_time`),
    KEY `idx_agent_v1_trace_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent V1 结构化编排追踪表';

-- -----------------------------------------------------
-- 21. RabbitMQ 异步任务死信队列记录表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `task_dead_letter` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `user_id`           BIGINT       NOT NULL COMMENT '所属用户 ID',
    `task_type`         VARCHAR(32)  NOT NULL COMMENT '任务类型：DEPLOYMENT/CONVERSION',
    `task_id`           BIGINT       NOT NULL COMMENT '业务任务 ID',
    `model_version_id`  BIGINT       DEFAULT NULL COMMENT '关联模型版本 ID',
    `runtime_mode`      VARCHAR(64)  DEFAULT NULL COMMENT '算力运行时模式',
    `object_key`        VARCHAR(512) DEFAULT NULL COMMENT '输入对象键',
    `original_filename` VARCHAR(255) DEFAULT NULL COMMENT '原始文件名',
    `request_id`        VARCHAR(128) DEFAULT NULL COMMENT '幂等请求 ID',
    `payload_json`      LONGTEXT     DEFAULT NULL COMMENT '原始消息体 JSON',
    `error_message`     TEXT         DEFAULT NULL COMMENT '失败/死信原因',
    `status`            VARCHAR(32)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/REPLAYED',
    `replay_count`      INT          NOT NULL DEFAULT 0 COMMENT '已重放次数',
    `created_time`      DATETIME     NOT NULL COMMENT '入库时间',
    `replayed_time`     DATETIME     DEFAULT NULL COMMENT '最近重放时间',
    PRIMARY KEY (`id`),
    KEY `idx_task_dead_letter_user_created` (`user_id`, `created_time`),
    KEY `idx_task_dead_letter_status` (`status`),
    KEY `idx_task_dead_letter_task` (`task_type`, `task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='RabbitMQ 异步任务死信队列记录表';

-- -----------------------------------------------------
-- 22. 系统管理与敏感操作审计日志表
-- -----------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_audit_log` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `trace_id`        VARCHAR(64)  DEFAULT NULL COMMENT '链路追踪 TraceId',
    `operator_id`     BIGINT       DEFAULT NULL COMMENT '操作人用户 ID',
    `operator_role`   VARCHAR(32)  DEFAULT NULL COMMENT '操作人角色',
    `module`          VARCHAR(64)  NOT NULL COMMENT '所属模块',
    `action`          VARCHAR(64)  NOT NULL COMMENT '动作标识',
    `http_method`     VARCHAR(16)  DEFAULT NULL COMMENT 'HTTP 请求方法',
    `request_uri`     VARCHAR(255) DEFAULT NULL COMMENT '请求 URI',
    `client_ip`       VARCHAR(64)  DEFAULT NULL COMMENT '客户端 IP',
    `request_summary` TEXT         DEFAULT NULL COMMENT '脱敏后的请求参数摘要',
    `status`          VARCHAR(32)  NOT NULL COMMENT '执行结果：SUCCESS/DENIED/FAILED',
    `error_message`   TEXT         DEFAULT NULL COMMENT '失败或拒绝原因',
    `latency_ms`      BIGINT       DEFAULT NULL COMMENT '执行耗时（毫秒）',
    `created_time`    DATETIME     NOT NULL COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_sys_audit_log_created_time` (`created_time`),
    KEY `idx_sys_audit_log_operator_created` (`operator_id`, `created_time`),
    KEY `idx_sys_audit_log_module_action` (`module`, `action`),
    KEY `idx_sys_audit_log_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统管理与敏感操作审计日志表';

-- -----------------------------------------------------
-- 23. 异步任务本地事务消息表（Transactional Outbox）
-- -----------------------------------------------------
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
