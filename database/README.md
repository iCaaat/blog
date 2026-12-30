# 博客 MySQL 初始化

本目录保存由 `project_admin` 建立的项目数据库对象和项目账号脚本。root 对 `project_admin` 的授权由 DBA 在数据库外手动执行，不放入项目 SQL 文件。当前开发环境使用单一 `blog` 账号连接项目数据库。脚本适用于 MySQL 8.0.46，文章正文使用 Markdown，字符集使用 utf8mb4。

## 目录结构

```text
database/
├── admin/                 项目数据库和项目账号
├── tables/                每张表一个同名 SQL 文件
├── migrations/            已有数据库的增量升级脚本
├── seed/                  可选的模块初始展示数据
├── verify/                项目账号连接和权限验证
└── README.md              执行顺序与数据库约定
```

新增表时，将建表语句放入 `tables/<表名>.sql`。账号和项目内授权放在 `admin/`。接入后端并采用 Flyway 后，持续演进的版本迁移放到服务端 Flyway 目录，避免与首次初始化脚本混用。

## 账号权限模型

`project_admin` 用于初始化项目数据库和项目账号。`blog` 是当前开发阶段唯一的项目账号，同时用于后端连接、建表、数据库迁移和数据管理。

`project_admin` 和 `blog` 的职责不同。`project_admin` 负责实例级初始化，`blog` 只拥有 `blog.*` 范围内的权限。不要将 `blog` 授予全局权限。

后续增加数据库时，仍由 `project_admin` 创建并为 `blog` 账号授予对应数据库范围的权限。

## 执行前检查

先确认连接身份、实例版本和权限。

```sql
SELECT VERSION(), CURRENT_USER();
SHOW GRANTS FOR CURRENT_USER;
SHOW DATABASES;
```

执行初始化前，root/DBA 应在数据库外为 `project_admin` 完成所需授权。脚本执行顺序如下。

| 顺序 | 文件 | 内容 |
| --- | --- | --- |
| 1 | `admin/00_创建项目数据库.sql` | 创建 `blog` 数据库 |
| 2 | `admin/01_创建项目用户.sql` | 创建 `blog` 并授予 `blog.*` 权限 |
| 3 | `tables/admin_users.sql` | 创建管理员账号表 |
| 4 | `tables/posts.sql` | 创建文章表、索引和约束 |
| 5 | `tables/file_folders.sql` | 创建文件目录表 |
| 6 | `tables/stored_files.sql` | 创建文件元数据表，引用文件目录表 |
| 7 | `tables/tool_resources.sql` | 创建工具收藏表，引用文件元数据表 |
| 8 | `seed/01_工具收藏示例.sql` | 初始化工具收藏的六条示例，按需执行 |
| 9 | `tables/file_icons.sql` | 创建应用图标缓存表，引用文件元数据表 |
| 10 | `tables/tool_resource_icons.sql` | 创建工具收藏的自定义图标表 |
| 11 | `tables/diary_entries.sql` | 创建日记表 |
| 12 | `tables/tool_resource_tags.sql` | 创建工具收藏标签表 |
| 13 | `tables/diary_notes.sql` | 创建分时短记表，引用日记日期 |
| 14 | `seed/02_diary_examples.sql` | 按需导入林间手记的五篇公开示例 |
| 15 | `tables/diary_weather.sql` | 创建每日天气快照表，引用日记日期 |
| 16 | `tables/access_passcodes.sql` | 创建按业务分类的访问口令表 |
| 17 | `tables/health_medicines.sql` | 创建药品目录 |
| 18 | `tables/health_medications.sql` | 创建健康档案药历表 |
| 19 | `tables/ai_settings.sql` | 创建 AI 模型配置表 |
| 19 | `tables/health_abnormalities.sql` | 创建身体异常及恢复记录表 |
| 20 | `tables/health_measurements.sql` | 创建健康指标测量记录表 |
| 21 | `tables/todo_snapshots.sql` | 创建待办事项数据快照、版本号与同步凭据表 |
| 22 | `tables/todo_sync_history.sql` | 创建待办事项历史快照表 |
| 23 | `tables/steam_settings.sql` | 创建 Steam 账号与查价运行配置表 |
| 24 | `tables/steam_watchlist.sql` | 创建 Steam 关注游戏与盯价记录表 |
| 25 | `verify/01_验证项目用户.sql` | 使用 `blog` 验证连接身份和数据库权限 |

第 1、2 步由初始化账号执行。后续建表和校验使用 `blog`。为已有库增加文件功能时，按第 5、6 步依次执行。已有文件功能的数据库接入工具收藏时，直接执行第 7 步，需迁入前台示例时执行第 8 步。

已有文件功能的数据库接入 EXE 图标时，执行 `tables/file_icons.sql`。图标按文件 ID 缓存为 PNG，删除原文件的数据库记录时自动清理图标。

已有工具收藏表的数据库，在启动读取版本号的后端前，以 `blog` 账号执行
[`migrations/01_tool_resources_version.sql`](migrations/01_tool_resources_version.sql)。
脚本可重复执行，已有条目的版本号默认为空。新数据库使用 `tables/tool_resources.sql` 建表即可。

开发脚本中的 `blog` 密码按当前约定写为 `Blog_dev*128`。生产环境必须通过环境变量、密钥管理设施或部署平台注入密码，不要复用开发密码。

账号 Host 当前使用 `localhost`，适用于 Spring Boot 与 MySQL 部署在同一台服务器的场景。后端在其他服务器或容器中运行时，按 MySQL 实际看到的来源地址调整账号 Host，并通过网络白名单或安全组限制连接来源。

## 项目账号职责

- `project_admin` 用于一次性初始化数据库和项目账号。
- `blog` 是当前唯一项目账号，拥有 `blog.*` 的全部权限，用于后端连接和数据库管理。

后台登录账号存放在 `admin_users` 表中，MySQL 连接继续使用 `blog`。管理员通过数据库单独初始化，密码保存为 BCrypt 哈希。初始化 SQL 只负责表结构。

### 已有服务器升级（管理员改密与日记导入）

1. 备份 `admin_users`、`diary_entries`、`diary_notes`，保存现有发布包和外部配置。确认日记两张表已经建立，缺少短记表时先执行 [tables/diary_notes.sql](tables/diary_notes.sql)。
2. 在项目根目录执行以下命令。第一条为账号表增加 `session_version`，可以重复执行。第二条只用来迁移原来的五篇公开示例。如果不需要这些示例，请跳过第二条。使用批处理模式，遇到错误立即停止，避免提交部分数据。

```sh
mysql -u blog -p blog < database/migrations/02_admin_session_version.sql
mysql --default-character-set=utf8mb4 -u blog -p blog < database/seed/02_diary_examples.sql
```

3. 确认 `SHOW COLUMNS FROM blog.admin_users LIKE 'session_version';` 返回一行，部署配套的后端和前端。保留原有的数据库、Redis、JWT 与文件存储配置。旧令牌缺少会话版本，首次升级后所有账号需重新登录，原密码保持有效。
4. 管理区右上角「修改密码」只修改当前登录的管理员。新密码至少 12 个字符，UTF-8 编码不超过 72 字节。更新哈希时同步增加该账号的会话版本。旧访问和刷新令牌在下次请求时失效，Redis 旧键按原有效期过期。若手工重置密码，也应在同一条 UPDATE 内执行 `session_version = session_version + 1`。
5. 在「写日记」检查导入结果。原先已有数据的日期整天跳过，包括私密草稿。若需回退应用，保留新增列，避免删除实际内容。旧后端不会校验会话版本，回退时需同时轮换 JWT 签名密钥，防止旧会话恢复。

## diary_entries 表

已有库升级时，在部署支持日记的后端之前，以 `blog` 账号执行一次
[`tables/diary_entries.sql`](tables/diary_entries.sql)。不需要修改文章表。
执行 `SHOW CREATE TABLE blog.diary_entries;` 检查主键和状态约束。

每个自然日一篇，日期不做时区转换。正文按纯文本保存。新建时状态为 `draft`，仅管理员可见。
发布后状态为 `published`，撤回后恢复草稿，方可再次编辑。每次写入都会增加版本号，防止旧页面覆盖更新。
阅读页只显示数据库中已公开的内容。撤回或删除后不会回退到前端示例。

[`seed/02_diary_examples.sql`](seed/02_diary_examples.sql) 是一次性数据导入脚本，请勿放到日常启动流程。已有日期不会重复导入，手工再次执行会补回已经整天删除的示例。2026-12-08 的标题由三条已公开短记共用，主表正文为空，状态为 draft。其余四篇以原日记形式公开。正文中单独成段的 `![说明](diary-art:forest)` 使用站内公开素材，可保留或整段删除。支持 forest、notebook、river、flowers、lamp，上传的私有图片仍使用文件 ID。

可用以下查询核对日期、状态和短记数量，结果中可能包含导入时已跳过的原有记录。

```sql
SELECT d.entry_date, d.status, COUNT(n.id) AS notes,
       COUNT(CASE WHEN n.status = 'published' THEN 1 END) AS public_notes
FROM blog.diary_entries d LEFT JOIN blog.diary_notes n ON n.entry_date = d.entry_date
WHERE d.entry_date IN ('2026-12-08','2026-12-07','2026-12-04','2026-11-29','2026-11-25')
GROUP BY d.entry_date, d.status ORDER BY d.entry_date DESC;
```

## diary_notes 表

已有日记库在部署新版后端前，以 `blog` 账号执行 [tables/diary_notes.sql](tables/diary_notes.sql)，再用 `SHOW CREATE TABLE blog.diary_notes;` 核对日期外键和索引。该脚本可重复执行。既有正文、图片引用、日期链接和发布状态都保留在原表。

新日期在首次保存短记时创建，原表正文留空，标题选填。短记按首次保存的北京时间和 ID 排序，每条独立维护发布状态与版本号。当天有任一公开内容即可从目录进入。原日记仍为草稿时，其正文和标题仅管理员可见。访客只能访问当天公开内容引用的照片和表情包。

## diary_weather 表

已有库请在部署新版后端前，使用 `blog` 账号执行 [tables/diary_weather.sql](tables/diary_weather.sql)。依赖 `diary_entries`，可重复执行，原有日记无需回填。

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/diary_weather.sql
```

管理页按日记日期保存一份天气，同一天的多条短记共用。新日期选择「随日记保存」会和首条短记一起写入。已有日记可单独保存、调整或移除天气，不改变正文版本与公开状态。删除最后一条记录时，外键会一并清理天气。通过口令验证的日记读者可获取 `weatherEffect` 和城市、天气描述、最低与最高气温。经纬度和天气版本仍仅在管理员接口返回。

管理页默认深圳，选中的城市保存在当前浏览器。没有快照时，浏览器向 [Open-Meteo](https://open-meteo.com/) 发送城市搜索词，或城市中心坐标、日期和天气字段。日期按所选城市的当地时间查询，较早的日期使用历史接口。当日气温范围和天气概况可保存，当前温度、湿度、风速仅供参考。请遵守 [Open-Meteo 免费服务条款](https://open-meteo.com/en/terms)，用于非商业用途并保留署名。

## access_passcodes 表

已有日记口令表的库，在部署新版后端前先备份 `diary_passcodes`，使用 `blog` 账号执行 [migrations/03_access_passcodes.sql](migrations/03_access_passcodes.sql)。脚本将原表升级为统一口令表，保留 ID、哈希和创建时间，并为已有口令设置 72 小时、版本 0 和日记分类。迁移后保留同名且可更新的日记分类视图，支持旧版后端在升级期间继续读取和维护日记口令。脚本可重复执行。新库直接执行 [tables/access_passcodes.sql](tables/access_passcodes.sql)。

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/migrations/03_access_passcodes.sql
```

管理员从「口令管理」按业务分类创建带备注的口令，数据库保存 BCrypt 哈希。每个口令独立设置验证后的授权时长（1～8760 小时），默认 72 小时。验证成功时 JWT 和 HttpOnly Cookie 使用相同时长，后端校验签名、到期时间、业务分类和口令版本。修改时长会增加版本并撤销此前授权，删除口令也会撤销授权。没有日记口令时访客无法阅读。原日记口令 API 地址兼容旧调用。管理员日记接口继续独立校验管理员身份；访客只能读取已发布日记及其正文引用的图片。

## health_medications 表

已有数据库启用健康档案前，先按上节升级统一口令表，再使用 `blog` 账号创建药品目录与药历表。

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/health_medicines.sql
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/health_medications.sql
```

药历表初始为空。已创建旧版药历表的数据库，在启动新版后端前执行 [migrations/04_health_medication_logs.sql](migrations/04_health_medication_logs.sql)，保留旧记录并新增服药时间和记录版本。旧记录的时间为空，页面显示未记录时间。

健康档案使用独立的 `HEALTH` 口令分类，在管理区「口令管理」中创建口令后可访问。通过口令验证即可在档案页新增、编辑和删除服药记录。每次服药单独存储，日期和分钟使用录入时选择的当地时间，列表按实际服药时间倒序查询。写入接口校验健康档案 Cookie、请求来源标头和记录版本。

## health_medicines 药品目录

已有药历表的数据库在发布新版后端前，按顺序执行：

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/health_medicines.sql
mysql --default-character-set=utf8mb4 -u blog -p blog < database/migrations/05_health_medicine_catalog.sql
```

管理员在健康档案管理页维护药品和附件。新增药历必须关联已启用的药品，药历仍保存当时的药名、剂量、频次和服药时间快照。旧药历的药品 ID 可以为空，编辑时可保留原名。停用药品后禁止新建该药品的服药记录，已有记录继续保留。图片与说明书引用私有文件 ID，独立存储配置为 `app.storage.health-root`（环境变量 `BLOG_HEALTH_STORAGE_ROOT`，开发默认 `./data/health-medicines`，服务器建议 `/opt/blog/data/health-medicines`）。普通文件列表排除这些附件，健康档案口令保护目录及附件访问。

## health_abnormalities 和 health_measurements 表

已有数据库启用健康情况板块前，执行两个可重复创建的表脚本：

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/health_abnormalities.sql
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/health_measurements.sql
```

已有 `health_abnormalities` 表的数据库在部署支持「持续时间」的新版后端前，以 `blog` 账号执行可重复运行的增量升级脚本（旧记录的 `duration` 默认为空；扩展部位沿用现有 `region VARCHAR(40)` 列，无需改列宽）：

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/migrations/06_health_abnormality_duration.sql
```

身体异常按正面、背面或全身部位记录名称、说明、可选持续时间（最多 60 字）、发现时间和可选恢复时间。健康指标按测量时间保存身高（cm）、体重（kg）及血压（mmHg），每次可记录一项或多项，血压需要同时录入收缩压和舒张压。所有时间使用录入者选择的当地时间。数据仅通过健康档案口令接口访问，编辑和删除校验记录版本。

## todo_snapshots 与 todo_sync_history 表

启用网页版待办事项与桌面端 `Todo.exe` 云同步协议 v1 前，依次执行两个可重复创建的表脚本：

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/todo_snapshots.sql
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/todo_sync_history.sql
```

`todo_snapshots` 保存待办快照（`tasks`、`groups`、`taskPlacement`）、持久化 `server_id`、桌面端同步令牌哈希 `token_hash`、数据结构版本 `schema_version` 与单调递增的 `version`。网页端通过独立 `TODO` 访问口令访问 `/api/todo/snapshot`，桌面端 `Todo.exe` 可直接配置博客地址、用户 ID `default` 及管理后台「口令管理 → 待办事项口令」生成的同步令牌，通过 `GET/PUT /api/v1/users/default/sync` 双向同步。每次写入前都会将上一版本归档至 `todo_sync_history`（每用户保留最近 50 份），写入时校验乐观锁，冲突返回 HTTP 409。

## steam_settings 与 steam_watchlist 表

已有数据库启用 Steam 游戏库、查价与关注盯价功能前，依次执行两个可重复创建的表脚本：

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/steam_settings.sql
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/steam_watchlist.sql
```

- `steam_settings` 为单例配置表（固定 `id = 1`），保存启用状态、64 位 `steam_id`、原始输入 `vanity_input`、AES-256-GCM 加密的 Steam Web API Key 与可选 ITAD API Key、默认区服、可选 HTTP 代理及账号数据快照缓存。前台刷新账号缓存不会递增 `revision`，避免与后台配置编辑产生冲突。
- `steam_watchlist` 保存关注游戏清单、当前价格/折扣、本站观测最低价（`lowest_cents`）、可选 ITAD 史低价、期望入手价（`target_cents`）及备注。
- 展示页 `/#/steam` 使用独立的 `STEAM` 访问口令分类（Cookie 为 `blog_steam_access`），请在管理区「口令管理 → Steam 口令」创建口令后访问。管理区 `/#/admin/steam` 仅限管理员角色访问。

相关后端环境变量（均可选，未配置数据库值时作为默认值/回退）：

| 变量 | 用途 | 默认值 |
| --- | --- | --- |
| `BLOG_STEAM_CONFIG_MASTER_KEY` | Steam 密钥加密主密钥（32 字节 Base64）；为空时依次从 `BLOG_AI_CONFIG_MASTER_KEY` 或 `BLOG_JWT_SECRET` 派生独立域密钥 | 空 |
| `BLOG_STEAM_WEB_API_KEY` | Steam Web API Key 回退值 | 空 |
| `BLOG_STEAM_ID` | 默认 64 位 SteamID 回退值 | 空 |
| `BLOG_STEAM_ITAD_API_KEY` | 可选 IsThereAnyDeal API Key 回退值（用于查询史低） | 空 |
| `BLOG_STEAM_DEFAULT_REGION` | 默认查价区服（`CN`/`HK`/`US`/`JP`/`GB`/`DE`） | `CN` |
| `BLOG_STEAM_PROXY_URL` | 可选 HTTP/HTTPS 代理地址回退值 | 空 |
| `BLOG_STEAM_ACCOUNT_CACHE_MINUTES` | 账号数据缓存有效期（分钟） | `15` |
| `BLOG_STEAM_API_BASE_URL` | Steam Web API 基地址 | `https://api.steampowered.com` |
| `BLOG_STEAM_STORE_BASE_URL` | Steam 商店接口基地址 | `https://store.steampowered.com` |
| `BLOG_STEAM_ITAD_BASE_URL` | IsThereAnyDeal API 基地址 | `https://api.isthereanydeal.com` |

## posts 表

- `id` 是内部自增主键。
- `slug` 是唯一的对外链接标识。应用负责校验它只包含小写英文、数字和连字符。
- `title`、`category` 和 `excerpt` 用于列表展示。`category` 首版作为文本保存。
- `body_markdown` 保存全文。`cover_url` 和 `cover_alt` 为可选封面地址及替代文字。
- `status` 取 `draft` 或 `published`。草稿不设置 `published_at`，已发布文章必须设置发布时间。公开接口必须过滤 `status = 'published'`。
- 时间字段按 UTC 解释。Spring JDBC 会话应设置 `time_zone = '+00:00'`。

首页最近文章查询示例。

```sql
SELECT slug, title, category, excerpt, cover_url, cover_alt, published_at
FROM blog.posts
WHERE status = 'published'
ORDER BY published_at DESC, id DESC
LIMIT 2;
```

## 文件存储

文件模块的接口、配置和联调说明见 [文件管理后端](../server/src/main/java/com/quzhijie/server/features/files/README.md)。

## 工具收藏

已有数据库升级时，在启动新版后端前执行 [`tables/tool_resource_tags.sql`](tables/tool_resource_tags.sql)。脚本可重复执行，原有工具默认没有标签。

- 分类作为文本保存在 `tool_resources` 中。条目显示状态由 `visible` 控制，新条目默认隐藏。
- 软件条目可通过 `installer_file_id` 关联一个安装包，文件存放目录由文件管理模块负责。文件删除后数据库自动解除关联，收藏条目继续保留。
- 公开接口仅返回显示中的条目，关联文件处于公开且可用状态时才返回下载所需的文件 ID。隐藏条目后公开卡片消失，已分享的文件链接仍由文件的公开状态控制。
- 既有数据库启用卡片图标时，先确认已执行 `tables/file_icons.sql`，再执行 `tables/tool_resource_icons.sql`。手动图标接受不超过 256 KB 的 PNG 或 JPEG，宽高各不超过 1024 像素，存为 64×64 PNG。手动图标优先于公开安装包的 EXE 图标。条目隐藏后，`GET /api/resources/{id}/icon` 返回 404。

## 执行注意事项

MySQL DDL 隐式提交。若某一步失败，先检查已经创建的账号、数据库和表，再从未完成的步骤继续。不要直接删除或重建已存在的对象。

## AI 配置管理

旧数据库升级时只需新增配置表（重复执行安全）：

```sh
mysql --default-character-set=utf8mb4 -u blog -p blog < database/tables/ai_settings.sql
```

管理区 `/#/admin/ai` 使用该表保存一套运行配置。没有记录时使用后端的初始 Spring AI 配置。保存后，下一次请求读取最新配置。

后端环境变量：

| 变量 | 用途 | 默认值 |
| --- | --- | --- |
| `BLOG_AI_CONFIG_MASTER_KEY` | AES-256-GCM 加密主密钥（32 字节 Base64） | 空，页面无法新增或更换数据库 Key |
| `BLOG_AI_CHAT_PROVIDER` | 初始启用状态，使用 `openai` 启用 | `none` |
| `BLOG_AI_BASE_URL` | 初始兼容接口地址 | `https://api.openai.com/v1` |
| `BLOG_AI_CHAT_MODEL` | 初始模型名称 | `gpt-4o-mini` |
| `BLOG_AI_API_TYPE` | 初始接口类型 | `chat-completions`（或 `responses`） |
| `BLOG_AI_API_KEY` | 未保存数据库 Key 时使用的 API Key | 空 |

在 Linux 上可用 `openssl rand -base64 32` 生成主密钥，将结果写入后端服务的私有环境配置并重启一次。在 Windows PowerShell 7 中可运行 `[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))` 生成。请单独备份主密钥，后续启动保持相同值，否则无法读取先前加密的 API Key。建议通过 HTTPS 或 SSH 隧道填写 Key。

开发机可在 `server/application-ai-local.yaml` 保留私有覆盖配置（已由 Git 忽略，且不打包进 JAR）。也可以直接使用环境变量。运行中修改数据库配置无需重启，只有设置服务器加密主密钥等环境变量时需要重启。
