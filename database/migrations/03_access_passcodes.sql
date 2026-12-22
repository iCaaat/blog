-- Preserve every existing diary passcode ID, hash and creation time in one ALTER TABLE.
-- Repeating this script after a successful upgrade verifies the new table instead.
SET @ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = 'blog' AND table_name = 'diary_passcodes' AND table_type = 'BASE TABLE'
), 'ALTER TABLE blog.diary_passcodes
    ADD COLUMN scope VARCHAR(32) NOT NULL DEFAULT ''DIARY'',
    ADD COLUMN validity_hours INT NOT NULL DEFAULT 72,
    ADD COLUMN session_version INT NOT NULL DEFAULT 0,
    ADD KEY idx_access_passcodes_scope (scope, created_at, id),
    ADD CONSTRAINT chk_access_passcodes_hours CHECK (validity_hours BETWEEN 1 AND 8760),
    ADD CONSTRAINT chk_access_passcodes_version CHECK (session_version >= 0),
    COMMENT = ''按业务分类的访问口令'',
    RENAME TO blog.access_passcodes',
    'SELECT COUNT(validity_hours), COUNT(session_version), COUNT(scope) FROM blog.access_passcodes');
PREPARE upgrade_passcodes FROM @ddl;
EXECUTE upgrade_passcodes;
DEALLOCATE PREPARE upgrade_passcodes;

-- Keep the deployed diary backend working until the new backend is installed.
-- The view is updatable and only exposes the diary scope.
CREATE OR REPLACE VIEW blog.diary_passcodes AS
    SELECT id, label, passcode_hash, created_at
    FROM blog.access_passcodes
    WHERE scope = 'DIARY'
    WITH CASCADED CHECK OPTION;
