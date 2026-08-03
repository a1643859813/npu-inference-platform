CREATE TABLE IF NOT EXISTS task_status_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    task_type VARCHAR(32) NOT NULL,
    task_id BIGINT NOT NULL,
    from_status VARCHAR(32) NULL,
    to_status VARCHAR(32) NOT NULL,
    message VARCHAR(512) NULL,
    created_time DATETIME NOT NULL,
    INDEX idx_task_status_log_user_task (user_id, task_type, task_id),
    INDEX idx_task_status_log_created_time (created_time)
);
