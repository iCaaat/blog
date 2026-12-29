CREATE TABLE IF NOT EXISTS access_passcodes (
    id CHAR(36) PRIMARY KEY, scope VARCHAR(32) NOT NULL DEFAULT 'DIARY', label VARCHAR(80) NOT NULL,
    passcode_hash VARCHAR(100) NOT NULL, validity_hours INT NOT NULL DEFAULT 72,
    session_version INT NOT NULL DEFAULT 0, created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS todo_snapshots (
    workspace_id VARCHAR(64) PRIMARY KEY,
    server_id CHAR(36) NOT NULL,
    token_hash CHAR(64),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    schema_version INT NOT NULL DEFAULT 1,
    version BIGINT NOT NULL DEFAULT 0,
    data_json CLOB,
    updated_at TIMESTAMP(3),
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS todo_sync_history (
    workspace_id VARCHAR(64) NOT NULL,
    version BIGINT NOT NULL,
    updated_at TIMESTAMP(3) NOT NULL,
    data_json CLOB NOT NULL,
    PRIMARY KEY (workspace_id, version),
    FOREIGN KEY (workspace_id) REFERENCES todo_snapshots (workspace_id)
);
