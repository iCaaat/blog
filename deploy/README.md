# 自动发布与服务器升级脚本

本目录包含本地一键发布脚本及服务器控制脚本备份，复用服务器现有 `/opt/blog` 目录结构与 `/opt/blog/rollback/.release.lock` 并发锁。

## 目录内容

```text
deploy/
├── .gitattributes          确保 shell 与服务器脚本使用 LF 换行
├── release.ps1             本地构建、校验、上传并触发远端升级（PowerShell 5.1+）
├── server/
│   ├── blog-upgrade        服务器升级与回滚脚本（安装至 /usr/local/sbin/blog-upgrade）
│   ├── blog-start          服务器现有启动脚本备份（/usr/local/sbin/blog-start）
│   ├── blog-stop           服务器现有停止脚本备份（/usr/local/sbin/blog-stop）
│   └── blog-restart        服务器现有重启脚本备份（/usr/local/sbin/blog-restart）
└── README.md               使用说明
```

## 前置条件

- 本机已配置 SSH 免密登录别名（默认 `myserver`），远端账号具备免密 `sudo` 权限。
- 本机已安装 `git`、`mvn`、`node`、`npm`、`tar`、`ssh`、`scp`。
- 服务器已安装 `mysql`、`mysqldump`、`flock`、`python3`、`curl`、`tar`。

## 首次安装 / 更新服务器升级脚本

```powershell
.\deploy\release.ps1 -InstallServerScript
```

该命令会将 `deploy/server/blog-upgrade` 以 `LF` 换行上传并安装到服务器的 `/usr/local/sbin/blog-upgrade`（`root:root`，`0755`）。

## 常用发布命令

在项目根目录执行：

```powershell
# 全量发布（默认从已提交的 HEAD 通过 git archive 干净构建，先跑前后端测试）
.\deploy\release.ps1

# 仅发布前端（不构建也不上传 162 MB 的后端 JAR）
.\deploy\release.ps1 -Scope frontend

# 仅发布后端
.\deploy\release.ps1 -Scope backend

# 携带增量 SQL 迁移脚本（升级前会自动备份 blog.sql）
.\deploy\release.ps1 -Sql database/migrations/06_health_abnormality_duration.sql

# 传入多个 SQL 脚本（按参数顺序执行）
.\deploy\release.ps1 -Sql database/migrations/a.sql,database/migrations/b.sql

# 跳过测试（仅在当前提交已跑完测试时使用）
.\deploy\release.ps1 -SkipTests

# 指定发布某个 Git 分支或提交哈希
.\deploy\release.ps1 -Ref develop

# 打包当前工作区（默认不会包含未提交/未跟踪文件，如需调试再显式指定）
.\deploy\release.ps1 -WorkingTree

# 预演检查，不做构建、上传或服务器修改
.\deploy\release.ps1 -DryRun
```

> 默认基于 `git archive` 干净导出 `HEAD`，不会把本地未提交的调试文件、IDE 配置或独立本地实验模块（如未提交的 `flower-shop`）误打进生产包。

## 服务器升级脚本执行流程

`/usr/local/sbin/blog-upgrade <staging_dir>` 自动执行：

1. 使用 `flock` 锁定 `/opt/blog/rollback/.release.lock`，防止并发发布。
2. 执行 `sha256sum -c checksums.sha256` 校验所有上传文件完整性。
3. 自动备份当前 `/opt/blog/backend/app.jar` 与 `/opt/blog/frontend/dist` 到 `/opt/blog/rollback/<时间>-<短哈希>/`。
4. 若本次携带 SQL 迁移：安全读取 `/etc/blog/backend.env` 中的 `BLOG_DB_PASSWORD`（默认 `blog@127.0.0.1:3306/blog`），先用 `mysqldump --no-tablespaces` 备份 `blog.sql`，再按顺序执行迁移；失败则立即中止，不切换应用。
5. 若本次包含后端 JAR：原子替换 `app.jar` 并调用 `/usr/local/sbin/blog-restart` 等待健康检查返回 `UP`；重启失败自动恢复旧 `app.jar` 并重启。
6. 若本次包含前端包：解压至 `dist.new` 校验 `index.html` 与权限后原子切换 `dist`。
7. 自动冒烟验收（`systemd active`、`/actuator/health`、`/index.html`、`/api/posts?size=1`）。
8. 清理 `/tmp/blog-release-*` 暂存目录，并输出 `ROLLBACK_DIR=...`。

## 一键回滚

```bash
ssh myserver "sudo /usr/local/sbin/blog-upgrade --rollback /opt/blog/rollback/<时间>-<短哈希>"
```

- 自动恢复快照中的 `app.jar` 与 `dist` 并重启验收。
- 若快照目录包含 `blog.sql`，脚本只给出路径提示，不自动覆盖数据库，避免误丢新数据；如需回退库表请人工确认后再导入。
