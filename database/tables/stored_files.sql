CREATE TABLE IF NOT EXISTS blog.stored_files (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    folder_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT UNSIGNED NOT NULL DEFAULT 0,
    sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
    purpose VARCHAR(32) NOT NULL,
    visibility VARCHAR(12) NOT NULL DEFAULT 'PRIVATE',
    state VARCHAR(12) NOT NULL DEFAULT 'UPLOADING',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_stored_files_storage_key (storage_key),
    KEY idx_stored_files_folder (folder_id, state, created_at, id),
    KEY idx_stored_files_visibility (visibility, state),
    CONSTRAINT fk_stored_files_folder FOREIGN KEY (folder_id) REFERENCES blog.file_folders(id),
    CONSTRAINT chk_stored_files_state CHECK (state IN ('UPLOADING', 'ACTIVE', 'DELETING')),
    CONSTRAINT chk_stored_files_visibility CHECK (visibility IN ('PRIVATE', 'PUBLIC'))
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '文件内容元数据';
