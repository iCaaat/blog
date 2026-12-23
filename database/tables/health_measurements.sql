CREATE TABLE IF NOT EXISTS blog.health_measurements (
    id CHAR(36) PRIMARY KEY,
    measured_at DATETIME NOT NULL,
    height_cm DECIMAL(5,2),
    weight_kg DECIMAL(5,2),
    systolic SMALLINT UNSIGNED,
    diastolic SMALLINT UNSIGNED,
    revision INT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_health_measurements_date (measured_at DESC, created_at DESC, id),
    CONSTRAINT chk_health_measurements_pair CHECK ((systolic IS NULL) = (diastolic IS NULL)),
    CONSTRAINT chk_health_measurements_items CHECK (height_cm IS NOT NULL OR weight_kg IS NOT NULL OR systolic IS NOT NULL)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '健康指标测量记录';
