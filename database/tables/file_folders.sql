CREATE TABLE IF NOT EXISTS blog.file_folders (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    parent_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
    name VARCHAR(255) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_file_folders_parent (parent_id),
    CONSTRAINT fk_file_folders_parent FOREIGN KEY (parent_id) REFERENCES blog.file_folders(id)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '文件管理逻辑目录';
