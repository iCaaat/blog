CREATE TABLE IF NOT EXISTS blog.health_abnormalities (
    id CHAR(36) PRIMARY KEY,
    region VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    title VARCHAR(100) NOT NULL,
    description TEXT,
    duration VARCHAR(60) NULL COMMENT '持续时间（选填）',
    observed_at DATETIME NOT NULL,
    resolved_at DATETIME NULL,
    revision INT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_health_abnormalities_date (observed_at DESC, created_at DESC, id),
    CONSTRAINT chk_health_abnormalities_time CHECK (resolved_at IS NULL OR resolved_at >= observed_at)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '身体异常及恢复记录';
