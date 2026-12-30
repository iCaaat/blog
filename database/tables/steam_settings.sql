CREATE TABLE IF NOT EXISTS blog.steam_settings (
    id TINYINT PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    steam_id VARCHAR(32) NOT NULL DEFAULT '',
    vanity_input VARCHAR(255) NOT NULL DEFAULT '',
    encrypted_api_key TEXT NULL,
    encrypted_itad_api_key TEXT NULL,
    default_region VARCHAR(8) NOT NULL DEFAULT 'CN',
    proxy_url VARCHAR(500) NULL,
    account_cache_json MEDIUMTEXT NULL,
    account_cached_at DATETIME(3) NULL,
    revision INT NOT NULL DEFAULT 1,
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT chk_steam_settings_singleton CHECK (id = 1)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Steam 账号与查价运行配置';
