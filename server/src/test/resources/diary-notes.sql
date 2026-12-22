CREATE TABLE IF NOT EXISTS access_passcodes (
    id CHAR(36) PRIMARY KEY, scope VARCHAR(32) NOT NULL DEFAULT 'DIARY', label VARCHAR(80) NOT NULL,
    passcode_hash VARCHAR(100) NOT NULL, validity_hours INT NOT NULL DEFAULT 72,
    session_version INT NOT NULL DEFAULT 0, created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS diary_entries (
    entry_date DATE PRIMARY KEY, title VARCHAR(120) NOT NULL, body MEDIUMTEXT NOT NULL,
    status VARCHAR(12) NOT NULL, revision INT NOT NULL
);
CREATE TABLE IF NOT EXISTS diary_weather (
    entry_date DATE PRIMARY KEY REFERENCES diary_entries(entry_date) ON DELETE CASCADE,
    city VARCHAR(120) NOT NULL, latitude DECIMAL(8,5) NOT NULL, longitude DECIMAL(8,5) NOT NULL,
    description VARCHAR(32) NOT NULL, weather_code SMALLINT, low_temp DECIMAL(4,1) NOT NULL,
    high_temp DECIMAL(4,1) NOT NULL, source VARCHAR(12) NOT NULL, version CHAR(32) NOT NULL
);
CREATE TABLE IF NOT EXISTS diary_notes (
    id CHAR(32) PRIMARY KEY, entry_date DATE NOT NULL, recorded_at TIMESTAMP(3) NOT NULL,
    body MEDIUMTEXT NOT NULL, status VARCHAR(12) NOT NULL, revision INT NOT NULL
);
