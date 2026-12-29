CREATE TABLE IF NOT EXISTS blog.todo_snapshots (
    workspace_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    server_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '持久化服务器实例 ID（协议 serverId）',
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '桌面端同步 Bearer Token 的 SHA-256 哈希',
    enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '桌面端同步是否启用',
    schema_version INT NOT NULL DEFAULT 1 COMMENT '数据结构版本',
    version BIGINT NOT NULL DEFAULT 0 COMMENT '数据版本号，每次保存递增，用于多端同步一致校验',
    data_json MEDIUMTEXT NULL COMMENT '待办数据快照（tasks/groups/taskPlacement）',
    updated_at DATETIME(3) NULL COMMENT '最后更新时间（UTC）',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (workspace_id),
    CONSTRAINT chk_todo_snapshots_schema CHECK (schema_version >= 1),
    CONSTRAINT chk_todo_snapshots_version CHECK (version >= 0)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '待办事项数据快照、版本号与同步凭据';
