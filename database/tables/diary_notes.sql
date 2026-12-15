CREATE TABLE IF NOT EXISTS blog.diary_notes (
    id CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    entry_date DATE NOT NULL,
    recorded_at DATETIME(3) NOT NULL COMMENT '首次保存时的北京时间',
    body MEDIUMTEXT NOT NULL,
    status VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    revision INT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_diary_notes_date_time (entry_date, recorded_at, id),
    KEY idx_diary_notes_date_status (entry_date, status),
    CONSTRAINT fk_diary_notes_entry FOREIGN KEY (entry_date) REFERENCES blog.diary_entries (entry_date),
    CONSTRAINT chk_diary_notes_status CHECK (status IN ('draft', 'published'))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '林间手记分时短记';
