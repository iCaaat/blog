-- 使用 blog 新建 TCP 连接，确认项目账号和数据库权限。
SELECT VERSION() AS mysql_version,
       CURRENT_USER() AS connected_account,
       CURRENT_ROLE() AS active_roles;

SHOW CREATE DATABASE blog;

SHOW CREATE TABLE blog.posts;

SHOW CREATE TABLE blog.diary_entries;

SHOW GRANTS FOR CURRENT_USER;

SELECT slug
FROM blog.posts
LIMIT 1;
