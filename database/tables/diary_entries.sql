CREATE TABLE blog.diary_entries (
    entry_date DATE NOT NULL COMMENT '日记所属自然日',
    title VARCHAR(120) NOT NULL,
    body MEDIUMTEXT NOT NULL,
    status VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'draft',
    revision INT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (entry_date),
    KEY idx_diary_status_date (status, entry_date DESC),
    CONSTRAINT chk_diary_status CHECK (status IN ('draft', 'published'))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '林间手记';
