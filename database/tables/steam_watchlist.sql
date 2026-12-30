CREATE TABLE IF NOT EXISTS blog.steam_watchlist (
    app_id BIGINT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    header_image VARCHAR(500) NOT NULL DEFAULT '',
    region VARCHAR(8) NOT NULL DEFAULT 'CN',
    currency VARCHAR(12) NOT NULL DEFAULT 'CNY',
    is_free BOOLEAN NOT NULL DEFAULT FALSE,
    initial_cents INT NULL,
    final_cents INT NULL,
    discount_percent INT NOT NULL DEFAULT 0,
    price_formatted VARCHAR(64) NOT NULL DEFAULT '',
    lowest_cents INT NULL,
    history_low_cents INT NULL,
    history_low_currency VARCHAR(12) NULL,
    target_cents INT NULL,
    note VARCHAR(240) NOT NULL DEFAULT '',
    release_date VARCHAR(64) NOT NULL DEFAULT '',
    price_updated_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    KEY idx_steam_watchlist_created (created_at DESC, app_id)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Steam 关注游戏与盯价记录';
