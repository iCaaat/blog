CREATE TABLE IF NOT EXISTS blog.tool_resource_icons (
    resource_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    png BLOB NOT NULL,
    PRIMARY KEY (resource_id),
    CONSTRAINT fk_tool_resource_icons_resource
        FOREIGN KEY (resource_id) REFERENCES blog.tool_resources(id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '工具收藏的自定义图标';
