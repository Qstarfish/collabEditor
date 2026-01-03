CREATE TABLE IF NOT EXISTS operation_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT COMMENT 'Operator ID',
    username VARCHAR(50) COMMENT 'Operator Username',
    operation VARCHAR(100) COMMENT 'Operation Type',
    method VARCHAR(10) COMMENT 'HTTP Method',
    params TEXT COMMENT 'Request Params',
    time BIGINT COMMENT 'Execution Time (ms)',
    ip VARCHAR(50) COMMENT 'IP Address',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Operation Logs';

-- Add default avatar column if not exists (already in init.sql but ensuring)
-- ALTER TABLE users ADD COLUMN avatar VARCHAR(255);
