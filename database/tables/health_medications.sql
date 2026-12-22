CREATE TABLE IF NOT EXISTS blog.health_medications (
    id CHAR(36) PRIMARY KEY,
    medication_date DATE NOT NULL,
    medication_time TIME NULL COMMENT '实际服药时间，旧记录允许为空',
    medication_name VARCHAR(200) NOT NULL,
    dosage VARCHAR(120),
    frequency VARCHAR(120),
    notes TEXT,
    revision INT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_health_medications_date (medication_date DESC, medication_time DESC, created_at DESC, id)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '健康档案药历';
