-- Add optional duration field to health abnormality records.
SET @ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'blog' AND table_name = 'health_abnormalities' AND column_name = 'duration'
), 'SELECT COUNT(duration) FROM blog.health_abnormalities',
    'ALTER TABLE blog.health_abnormalities
        ADD COLUMN duration VARCHAR(60) NULL COMMENT ''持续时间（选填）'' AFTER description');
PREPARE upgrade_abnormalities FROM @ddl;
EXECUTE upgrade_abnormalities;
DEALLOCATE PREPARE upgrade_abnormalities;
