CREATE TABLE IF NOT EXISTS access_passcodes (
    id CHAR(36) PRIMARY KEY, scope VARCHAR(32) NOT NULL DEFAULT 'DIARY', label VARCHAR(80) NOT NULL,
    passcode_hash VARCHAR(100) NOT NULL, validity_hours INT NOT NULL DEFAULT 72,
    session_version INT NOT NULL DEFAULT 0, created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS health_medications (
    id CHAR(36) PRIMARY KEY, medication_date DATE NOT NULL, medication_time TIME, medication_name VARCHAR(200) NOT NULL,
    dosage VARCHAR(120), frequency VARCHAR(120), notes TEXT, revision INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS health_abnormalities (
    id CHAR(36) PRIMARY KEY, region VARCHAR(40) NOT NULL, title VARCHAR(100) NOT NULL,
    description TEXT, observed_at TIMESTAMP NOT NULL, resolved_at TIMESTAMP,
    revision INT NOT NULL DEFAULT 1, created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS health_measurements (
    id CHAR(36) PRIMARY KEY, measured_at TIMESTAMP NOT NULL, height_cm DECIMAL(5,2),
    weight_kg DECIMAL(5,2), systolic SMALLINT, diastolic SMALLINT,
    revision INT NOT NULL DEFAULT 1, created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
