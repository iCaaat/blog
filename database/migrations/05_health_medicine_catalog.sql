-- Execute tables/health_medicines.sql before this migration.
-- The existing medication name is the historical snapshot and is preserved.
SET @ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'blog' AND table_name = 'health_medications' AND column_name = 'medicine_id'
), 'SELECT COUNT(medicine_id) FROM blog.health_medications',
    'ALTER TABLE blog.health_medications
        ADD COLUMN medicine_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL AFTER medication_name,
        ADD KEY idx_health_medications_medicine (medicine_id),
        ADD CONSTRAINT fk_health_medications_medicine FOREIGN KEY (medicine_id) REFERENCES blog.health_medicines(id)');
PREPARE upgrade_medicine_catalog FROM @ddl;
EXECUTE upgrade_medicine_catalog;
DEALLOCATE PREPARE upgrade_medicine_catalog;
