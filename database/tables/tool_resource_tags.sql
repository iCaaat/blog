CREATE TABLE IF NOT EXISTS blog.tool_resource_tags (
    resource_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name VARCHAR(80) NOT NULL,
    PRIMARY KEY (resource_id, name),
    CONSTRAINT fk_tool_resource_tags_resource
        FOREIGN KEY (resource_id) REFERENCES blog.tool_resources(id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_as_ci
  COMMENT = '工具收藏条目的标签';
