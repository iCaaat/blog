CREATE TABLE IF NOT EXISTS blog.file_icons (
    file_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    png BLOB,
    PRIMARY KEY (file_id),
    CONSTRAINT fk_file_icons_file FOREIGN KEY (file_id) REFERENCES blog.stored_files(id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
  COMMENT = '文件应用图标缓存，NULL 表示未提取到图标';
