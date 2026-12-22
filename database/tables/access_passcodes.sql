CREATE TABLE IF NOT EXISTS blog.access_passcodes (
    id CHAR(36) PRIMARY KEY,
    scope VARCHAR(32) NOT NULL DEFAULT 'DIARY',
    label VARCHAR(80) NOT NULL,
    passcode_hash VARCHAR(100) NOT NULL,
    validity_hours INT NOT NULL DEFAULT 72,
    session_version INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_access_passcodes_scope (scope, created_at, id),
    CONSTRAINT chk_access_passcodes_hours CHECK (validity_hours BETWEEN 1 AND 8760),
    CONSTRAINT chk_access_passcodes_version CHECK (session_version >= 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '按业务分类的访问口令';
