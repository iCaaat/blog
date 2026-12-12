-- Apply to an existing blog database before starting the new server.
SET @blog_tool_version_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'blog' AND table_name = 'tool_resources' AND column_name = 'version'),
    'SELECT ''tool_resources.version already exists''',
    'ALTER TABLE blog.tool_resources ADD COLUMN version VARCHAR(80) DEFAULT NULL AFTER platforms'
);
PREPARE blog_tool_version_migration FROM @blog_tool_version_sql;
EXECUTE blog_tool_version_migration;
DEALLOCATE PREPARE blog_tool_version_migration;
