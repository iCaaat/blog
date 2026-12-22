-- Add the time of each dose and a revision for concurrent corrections.
SET @ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'blog' AND table_name = 'health_medications' AND column_name = 'medication_time'
), 'SELECT COUNT(medication_time), COUNT(revision) FROM blog.health_medications',
    'ALTER TABLE blog.health_medications
        ADD COLUMN medication_time TIME NULL COMMENT ''实际服药时间，旧记录允许为空'' AFTER medication_date,
        ADD COLUMN revision INT NOT NULL DEFAULT 1 AFTER notes,
        DROP INDEX idx_health_medications_date,
        ADD KEY idx_health_medications_date (medication_date DESC, medication_time DESC, created_at DESC, id)');
PREPARE upgrade_medications FROM @ddl;
EXECUTE upgrade_medications;
DEALLOCATE PREPARE upgrade_medications;
