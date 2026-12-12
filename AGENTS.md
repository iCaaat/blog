# AI 开发约定

## 协作流程

- 收到新需求后，可以直接检查代码、配置和 Git 状态。先给出拟改内容和实现范围，收到用户明确确认后再写入文件。已有确认覆盖本次方案内的实现、验证和必要修复。
- 用户已允许按需下载实现所需的依赖。先复用项目现有依赖和组件，确有需要时从官方来源安装，并同步对应的锁文件。
- 普通读写、文本搜索和小补丁使用工具自带的文件和终端能力。IDEA MCP 可用时，语义查找、调用关系、跨文件重构和 IDE 调试优先使用它。IDEA MCP 是可选工具。
- 尊重工作区里已有的改动。完成后说明改动位置、实际验证结果和仍待确认的事项。

## 项目结构

- `web/` 是 Vue 3、Vite 和 Vue Router 前端。`server/` 是 Spring Boot 后端，使用 MyBatis-Plus 访问 MySQL。后台认证位于 `features/auth/`，通用 JWT 与 Spring Security 配置位于 `security/`。JWT 由 Spring Security Resource Server 校验，刷新会话通过 Redis 原子轮换，`/api/admin/**` 要求管理员角色。管理员在数据库单独初始化，管理员表脚本仅包含表结构。Flyway 待迁移目录和基线策略确定后启用。
- 根目录 `database/` 按 `admin/`、`tables/`、`verify/` 分目录存放项目初始化 SQL 和数据库设计说明。`tables/` 中每张表单独使用与表名相同的 `.sql` 文件。root 授予 `project_admin` 的权限通过独立 DBA 操作完成，不将管理账号授权语句写入项目 SQL 文件。当前开发阶段按用户约定在项目 SQL 和本地配置中使用 `blog` 开发密码，生产环境必须通过环境变量或密钥管理注入密码。
- 按功能在 `web/src/features/<功能名>/` 下组织页面、局部组件和数据。多个功能都使用的通用组件放在 `web/src/components/`。`/#/files` 登录后浏览和下载真实文件，复用管理员文件接口。`/#/admin/files` 负责文件和目录管理。工具收藏由 `/api/resources` 读取，通过 `/#/admin/resources` 管理。
- `web/src/App.vue` 负责站点外壳。`web/src/features/appearance/` 管理全站显示设置；状态和可选项分别位于 `web/src/composables/useAppearance.js` 和 `web/src/config/appearance.js`。`web/src/router/index.js` 注册命名路由并处理页面标题和滚动。路由使用 hash 模式以支持静态预览，修改入口时保留现有路径和链接行为。
- `web/src/config/navigation.js` 统一管理模块入口。新增模块时，建立功能目录、注册命名路由，并为入口配置 `to` 和展示分组。`showOnHome` 控制首页展示，`cover` 是可选首页封面。筹备阶段省略 `to`，界面会显示「规划中」。
- 公开文章由 `/api/posts` 提供，管理区文章通过 `/api/admin/posts` 读写。首页最近更新最多显示两篇，零篇时收起。首页首屏使用站名、两个入口和山湖图，图文卡片取自导航配置。
- 通用文件后端位于 `server/src/main/java/com/quzhijie/server/features/files/`。其他业务引用文件 ID，文件内容通过 `FileStorage` 读写。管理接口要求管理员角色，新文件默认私有。

## 开发约定

- 前端通用 HTTP 请求使用 `web/src/api/http.js`。后台请求复用 `adminSession` 处理访问令牌和刷新重试，模块接口和页面状态放在对应功能目录。沿用现有路由和接口约定，改动响应结构时同步检查调用方。
- 后端按业务在 `features/<功能名>/` 下组织控制器、服务、DTO、实体和 Mapper。控制器处理 HTTP 请求和输入校验，业务规则、事务及状态变更由服务层负责。对外响应使用 DTO，只返回调用方需要的字段。
- `application.yaml` 导入按职责拆分的配置。数据库、Redis、JWT 和文件存储分别维护在 `application-database.yaml`、`application-redis.yaml`、`application-security.yaml` 和 `application-storage.yaml`。新增可变配置时提供环境变量入口，并记录其用途及开发默认值。
- 正文图片在 Markdown 中使用 `article-image:<文件 ID>` 引用。后台通过管理员接口预览，公开正文通过文章图片接口访问。维护这条链路时，验证草稿权限、发布后访客访问，以及撤回或移除引用后的行为。
- 数据库结构有变更时，同步对应建表脚本和执行说明，并明确已有数据库的升级步骤。共享开发库联调使用能准确定位的测试数据，验收结束后只清理由本次验证创建的记录和文件。

## 样式和资源

- `web/src/styles/global.css` 是全站 CSS 入口，集中维护 `--font-ui`、`--font-heading`、`--font-code`、`--color-*` 等变量。标题默认继承界面字体，代码块使用等宽字体。
- `web/src/styles/themes.css` 通过根元素的 `data-theme` 与 `data-color-mode` 覆盖主题变量。字体通过 `data-font` 和全局字体变量切换。页面布局和组件变体就近放在 Vue 文件的 `<style scoped>` 中。
- 表单控件、弹出层等成熟交互优先复用 Element Plus。小型、站点专属的页面布局和视觉效果继续自定义。对 Element Plus 控件按需引入，使用全站颜色变量统一外观。
- `web/src/composables/useAppearance.js` 统一应用并持久化风格、色调和字体。新增外观选项时，更新对应配置和全局 CSS，并保留现有本地偏好的兼容读取。
- 公共图片、图标和字体许可证放在 `web/public/`。需要由 Vite 按部署路径处理的网页字体放在 `web/src/assets/fonts/`，并从 CSS 以相对路径引入。源泉圆体只包含当前页面和设置面板使用的汉字。新增中文文案时补充字形子集，或通过字体栈使用系统回退。
- 界面文案使用简体中文。入口根据实际行为使用链接、按钮或普通内容，保留键盘焦点和可辨识的状态。

## 验证

- 前端在 `web/` 下用 `npm run dev` 启动开发预览，用 `node --test` 跑测试、`npm run build` 验证生产构建。依赖尚未安装时可用 `npm ci`。
- 后端在 `server/` 下用 `mvn test` 验证。默认测试与项目环境联调结果分别说明。改动跨越前后端时，从实际页面入口验证正常流程、失败反馈和刷新后的状态。
- 页面或主题改动要检查桌面和手机宽度。涉及首页、导航或文章时，顺着受影响的入口验证页面跳转，同时检查相关空状态和刷新后的行为。

## Git 与提交

- 当前开发分支为 `develop`。收到提交要求后先用 `git status --short` 核对分支和工作区，再按已确认的范围选择暂存文件。推送、合并、改写历史需分别获得明确授权。
- 一次提交聚焦一项功能、修复或经确认的里程碑。提交标题使用 `类型(模块): 简短说明`，例如 `feat(files): 接入后台文件管理`。常用类型为 `feat`、`fix`、`docs`、`refactor`、`test` 和 `chore`。跨模块里程碑可用 `blog` 作为模块。需要解释原因、影响范围或升级步骤时，在提交正文说明。
- 暂存后运行 `git diff --cached --check`，并检查 `git diff --cached`。提交范围包含相关源码、SQL、锁文件和测试。本机 IDE 设置、构建产物、日志、联调数据、临时管理员凭据和生产密钥留在本地。已约定的 `blog` 开发数据库默认值按数据库约定处理。
- 提交后用 `git status --short` 和 `git log -1 --oneline` 核对结果，向用户报告分支、提交哈希、实际验证结果及剩余工作区改动。
