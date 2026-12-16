SET @ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'blog' AND table_name = 'admin_users' AND column_name = 'session_version'
), 'SELECT 1', 'ALTER TABLE blog.admin_users ADD COLUMN session_version INT NOT NULL DEFAULT 0 AFTER password_hash');
PREPARE upgrade_admin FROM @ddl;
EXECUTE upgrade_admin;
DEALLOCATE PREPARE upgrade_admin;
