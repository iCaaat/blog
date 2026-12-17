# 文件管理后端

使用 `blog` 先执行 `database/tables/file_folders.sql`，再执行 `database/tables/stored_files.sql`。MySQL 保存目录及文件元数据，文件内容保存在 `FileStorage` 的本地实现中。逻辑目录、显示名称和文件 ID 与磁盘存储标识各自独立。

## 配置

由 `application.yaml` 加载 `application-storage.yaml`。相对存储路径以 Java 进程工作目录为准。

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `BLOG_STORAGE_ROOT` | `./data/files` | 文件内容目录 |
| `BLOG_DIARY_STORAGE_ROOT` | `./data/diary-images` | 日记照片和表情包的独立目录 |
| `BLOG_MAX_FILE_SIZE` | `512MB` | 普通文件上传上限 |
| `BLOG_MAX_IMAGE_SIZE` | `10MB` | 文章图片上传及图片预览验证的大小上限 |
| `BLOG_MAX_REQUEST_SIZE` | `520MB` | Multipart 请求总大小上限 |

## 管理接口

以下路径以 `/api/admin` 开头，要求 `Authorization: Bearer <accessToken>` 与管理员角色。

| 方法 | 路径 | 参数或请求体 |
| --- | --- | --- |
| GET | `/file-folders` | `parentId` 可省略，默认列出根目录下的文件夹 |
| POST | `/file-folders` | JSON，`name` 和可选的 `parentId` |
| GET | `/file-folders/{id}/path` | 从顶层目录到当前目录的路径，供面包屑和旧地址定位 |
| PATCH | `/file-folders/{id}/name` | JSON，`name` |
| PATCH | `/file-folders/{id}/parent` | JSON，`parentId` 为目标父目录 ID，传 `null` 移至根目录 |
| DELETE | `/file-folders/{id}` | 删除空目录。有文件或子目录时返回 409，同一 ID 可安全重试 |
| GET | `/files` | 当前目录的文件。支持 `folderId`、`q`、`purpose`、`page`、`size`，默认从根目录第 1 页开始，每页 20 条 |
| POST | `/files` | Multipart，`file` 必填，可带 `folderId`、`purpose` |
| GET | `/files/{id}` | 文件元数据、SHA-256 和可用的下载或预览链接 |
| PATCH | `/files/{id}/name` | JSON，`name` |
| PATCH | `/files/{id}/folder` | JSON，`folderId` 为目标目录 ID，传 `null` 移至根目录 |
| PATCH | `/files/{id}/visibility` | JSON，`visibility` 为 `PUBLIC` 或 `PRIVATE` |
| DELETE | `/files/{id}` | 删除文件。同一 ID 可安全重试 |
| GET、HEAD | `/files/{id}/download` | 附件下载，保留中文文件名 |
| GET | `/files/{id}/icon` | 管理员读取 EXE 的 64×64 PNG 图标，无图标时返回 404 |
| GET、HEAD | `/files/{id}/preview` | 通过校验的 PNG、JPEG、GIF 在浏览器内显示 |

`purpose` 默认是 `GENERAL`，另有 `DIARY_IMAGE`、`ARTICLE_IMAGE`、`ARTICLE_ATTACHMENT`、`SOFTWARE`、`DOCUMENT`。图片校验依据实际内容。普通文件及安装包以附件方式下载。

执行 `database/tables/file_icons.sql` 启用 EXE 图标缓存。新上传的 EXE 在保存后提取，已有文件在第一次请求图标时提取。解析只读取 PE 图标资源，支持 PE32、PE32+、PNG 和常见未压缩的位图图标。无图标的结果也会缓存，读取或缓存出错时使用通用图标。文件本体继续由 `FileStorage` 保存。

文件夹移动校验目标路径，禁止移动到自身或下级目录。重命名和移动保留目录及文件 ID，原有文件链接继续可用。目录删除通过现有外键检查，正在上传或删除中的文件也会占用目录。

## 公开访问

新文件为 `PRIVATE`。设为 `PUBLIC` 后，可通过 `GET /api/files/{id}/download` 下载，支持的位图还可嵌入 `/api/files/{id}/preview`。两条路径都支持 `HEAD`。文件转回私有后，公开接口返回 404。其他业务应保存文件 ID，并按需使用相应的接口 URL。

下载会流式读取磁盘文件。单段字节范围（例如 `Range: bytes=0-1023`）返回 206，无法满足的范围返回 416。接口当前用 `Cache-Control: no-store`，便于及时反映可见性变化。

## 文章正文图片

编辑器上传使用 `ARTICLE_IMAGE`，正文以 `![图片](article-image:<文件 ID>)` 保存引用。后台预览通过管理员接口读取。公开文章通过 `GET /api/posts/{slug}/images/{id}` 加载对应图片，服务端同时校验文章已发布、正文包含图片引用及文件用途。撤回文章或移除引用后，对应的文章图片地址返回 404。发布和保存公开修改时会检查引用的文件是否可用于文章。

## 日记正文图片

日记照片和表情包以 `DIARY_IMAGE` 用途上传，保持私有。通过阅读口令验证后，访客通过 `GET /api/diary/{date}/images/{id}` 获取当天已发布的原日记或短记正文引用的图片。保存草稿和发布时都会校验引用。当天最后一处公开引用撤回后，图片链接返回 404。未通过口令验证的访问返回 401。

日记图片默认从个人文件和个人文件管理列表中排除，新上传的图片保存在 `app.storage.diary-root` 指定的目录。管理员仍可通过文件 ID 预览，磁盘文件名和正文引用方式不变。旧版存储目录中的日记图片在迁移前仍然可读。

### 已有图片迁移

迁移前停止后端并备份文件元数据。服务器将 `app.storage.diary-root` 设置为实际目录（例如 `/opt/blog/data/diary-images`），确保运行后端的账号可读写该目录。以具备文件读写权限的账号运行以下步骤，路径根据服务器配置填写。迁移脚本运行后确认新目录及图片的属主和权限可供后端账号读写，归档目录只对运维账号开放。

```sh
mysql -u blog -p -N -B blog -e "SELECT storage_key,size_bytes,sha256 FROM stored_files WHERE purpose='DIARY_IMAGE' AND state='ACTIVE' ORDER BY id" > diary-images.tsv
python3 server/deploy/migrate-diary-images.py /opt/blog/data/files /opt/blog/data/diary-images /opt/blog/rollback/RELEASE/diary-originals < diary-images.tsv
mysql -u blog -p blog -e "UPDATE stored_files SET folder_id=NULL WHERE purpose='DIARY_IMAGE' AND folder_id IS NOT NULL"
```

迁移脚本根据元数据检查文件长度和 SHA-256，将校验一致的图片复制至新目录后再归档旧副本，可重复运行。恢复旧版时将归档的原始文件按同名恢复到普通存储目录。没有数据库结构变更。迁移结束后启动新版，检查个人文件列表、后台预览及口令验证后的日记图片。

## 文件状态

上传先建立 `UPLOADING` 元数据，写入磁盘并完成校验后转为 `ACTIVE`。删除先转为 `DELETING`，磁盘清理成功后移除记录。列表、详情和内容接口只返回 `ACTIVE` 文件。

磁盘清理失败时，可用同一文件 ID 重试删除。进程异常中止后若残留 `UPLOADING` 记录或 `.upload-*.tmp` 临时文件，须由管理员在确认上传已停止后清理，当前没有自动回收任务。
