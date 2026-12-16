CREATE TABLE IF NOT EXISTS blog.diary_weather (
    entry_date DATE NOT NULL,
    city VARCHAR(120) NOT NULL,
    latitude DECIMAL(8,5) NOT NULL,
    longitude DECIMAL(8,5) NOT NULL,
    description VARCHAR(32) NOT NULL,
    weather_code SMALLINT NULL,
    low_temp DECIMAL(4,1) NOT NULL,
    high_temp DECIMAL(4,1) NOT NULL,
    source VARCHAR(12) NOT NULL,
    version CHAR(32) NOT NULL,
    PRIMARY KEY (entry_date),
    CONSTRAINT fk_diary_weather_day FOREIGN KEY (entry_date) REFERENCES blog.diary_entries (entry_date) ON DELETE CASCADE,
    CONSTRAINT chk_diary_weather_range CHECK (low_temp <= high_temp)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '仅管理页可见的每日天气快照';
