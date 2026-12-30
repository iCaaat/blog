CREATE TABLE IF NOT EXISTS access_passcodes (
    id CHAR(36) PRIMARY KEY,
    scope VARCHAR(32) NOT NULL DEFAULT 'DIARY',
    label VARCHAR(80) NOT NULL,
    passcode_hash VARCHAR(100) NOT NULL,
    validity_hours INT NOT NULL DEFAULT 72,
    session_version INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS steam_settings (
    id TINYINT PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    steam_id VARCHAR(32) NOT NULL DEFAULT '',
    vanity_input VARCHAR(255) NOT NULL DEFAULT '',
    encrypted_api_key TEXT NULL,
    encrypted_itad_api_key TEXT NULL,
    default_region VARCHAR(8) NOT NULL DEFAULT 'CN',
    proxy_url VARCHAR(500) NULL,
    account_cache_json CLOB NULL,
    account_cached_at TIMESTAMP(3) NULL,
    revision INT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS steam_watchlist (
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
    price_updated_at TIMESTAMP(3) NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

DELETE FROM steam_watchlist;
DELETE FROM steam_settings;
DELETE FROM access_passcodes;
