CREATE TABLE IF NOT EXISTS ai_settings (
    id TINYINT PRIMARY KEY,
    enabled BOOLEAN NOT NULL,
    base_url VARCHAR(500) NOT NULL,
    model_name VARCHAR(160) NOT NULL,
    api_type VARCHAR(24) NOT NULL,
    encrypted_key TEXT,
    revision INT NOT NULL
);
DELETE FROM ai_settings;
