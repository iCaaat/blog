CREATE TABLE IF NOT EXISTS blog.tool_resources (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name VARCHAR(120) NOT NULL,
    type VARCHAR(12) NOT NULL,
    category VARCHAR(80) NOT NULL,
    description VARCHAR(500) NOT NULL,
    platforms VARCHAR(255) NOT NULL DEFAULT '',
    version VARCHAR(80) DEFAULT NULL,
    website_url VARCHAR(1024) DEFAULT NULL,
    download_url VARCHAR(1024) DEFAULT NULL,
    installer_file_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
    visible BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    KEY idx_tool_resources_visible (visible, category, name),
    CONSTRAINT fk_tool_resources_installer FOREIGN KEY (installer_file_id)
        REFERENCES blog.stored_files(id) ON DELETE SET NULL,
    CONSTRAINT chk_tool_resources_type CHECK (type IN ('SOFTWARE', 'WEB')),
    CONSTRAINT chk_tool_resources_web CHECK (type <> 'WEB' OR (website_url IS NOT NULL AND download_url IS NULL))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '工具收藏条目';
