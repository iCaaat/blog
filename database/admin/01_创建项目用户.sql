-- 由 project_admin 执行。先运行 00_创建项目数据库.sql。
-- 开发环境暂时使用单一项目账号，后端和数据库管理均通过该账号连接。
-- 生产部署时应通过环境变量或密钥管理替换密码，不要继续使用此开发密码。
CREATE USER IF NOT EXISTS 'blog'@'localhost'
    IDENTIFIED BY 'Blog_dev*128';

GRANT ALL PRIVILEGES ON blog.* TO 'blog'@'localhost';
