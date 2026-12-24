CREATE TABLE IF NOT EXISTS blog.health_medicines (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    specification VARCHAR(160),
    manufacturer VARCHAR(200),
    default_dosage VARCHAR(120),
    default_frequency VARCHAR(120),
    notes TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    image_file_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    leaflet_file_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    revision INT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    KEY idx_health_medicines_active (active, name, id),
    CONSTRAINT fk_health_medicines_image FOREIGN KEY (image_file_id) REFERENCES blog.stored_files(id),
    CONSTRAINT fk_health_medicines_leaflet FOREIGN KEY (leaflet_file_id) REFERENCES blog.stored_files(id)
) ENGINE = InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '药品目录';
