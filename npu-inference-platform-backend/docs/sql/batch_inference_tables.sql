CREATE TABLE IF NOT EXISTS batch_inference_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    model_id BIGINT NOT NULL,
    model_version_id BIGINT NOT NULL,
    task_name VARCHAR(255) DEFAULT NULL,
    total_count INT DEFAULT 0,
    success_count INT DEFAULT 0,
    failed_count INT DEFAULT 0,
    avg_latency_ms DECIMAL(12, 3) DEFAULT NULL,
    remote_model_path VARCHAR(512) DEFAULT NULL,
    remote_input_dir VARCHAR(512) DEFAULT NULL,
    remote_output_path VARCHAR(512) DEFAULT NULL,
    infer_command TEXT,
    result_json LONGTEXT,
    stdout LONGTEXT,
    stderr LONGTEXT,
    status VARCHAR(32) NOT NULL,
    error_message TEXT,
    created_time DATETIME NOT NULL,
    started_time DATETIME DEFAULT NULL,
    finished_time DATETIME DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_batch_inference_task_user_id (user_id),
    KEY idx_batch_inference_task_model_version_id (model_version_id),
    KEY idx_batch_inference_task_created_time (created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS batch_inference_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    batch_task_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    input_filename VARCHAR(255) NOT NULL,
    target VARCHAR(128) DEFAULT NULL,
    confidence DECIMAL(18, 12) DEFAULT NULL,
    latency_ms DECIMAL(12, 3) DEFAULT NULL,
    success TINYINT(1) NOT NULL,
    status VARCHAR(32) NOT NULL,
    error_message TEXT,
    created_time DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_batch_inference_item_task_id (batch_task_id),
    KEY idx_batch_inference_item_user_id (user_id),
    CONSTRAINT fk_batch_inference_item_task
        FOREIGN KEY (batch_task_id)
        REFERENCES batch_inference_task (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
