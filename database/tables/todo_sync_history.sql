CREATE TABLE IF NOT EXISTS blog.todo_sync_history (
    workspace_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version BIGINT NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    data_json MEDIUMTEXT NOT NULL,
    PRIMARY KEY (workspace_id, version),
    CONSTRAINT fk_todo_sync_history_workspace FOREIGN KEY (workspace_id) REFERENCES blog.todo_snapshots (workspace_id)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '待办事项历史快照（每用户保留最近 50 份）';
