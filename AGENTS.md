# AI 开发约定

## 协作流程

- 收到新需求后，可以直接检查代码、配置和 Git 状态。先给出拟改内容和实现范围，收到用户明确确认后再写入文件。已有确认覆盖本次方案内的实现、验证和必要修复。
- 用户已允许按需下载实现所需的依赖。先复用项目现有依赖和组件，确有需要时从官方来源安装，并同步对应的锁文件。
- 普通读写、文本搜索和小补丁使用工具自带的文件和终端能力。IDEA MCP 可用时，语义查找、调用关系、跨文件重构和 IDE 调试优先使用它。IDEA MCP 是可选工具。
- 尊重工作区里已有的改动。完成后说明改动位置、实际验证结果和仍待确认的事项。

## 项目结构

- `web/` 是 Vue 3、Vite 和 Vue Router 前端。`server/` 是 Spring Boot 后端，当前前端预览使用静态数据。
- 按功能在 `web/src/features/<功能名>/` 下组织页面、局部组件和数据。现有功能是 `home`、`blog`、`hub`。多个功能都使用的通用组件放在 `web/src/components/`。
- `web/src/App.vue` 负责站点外壳。`web/src/features/appearance/` 管理全站显示设置；状态和可选项分别位于 `web/src/composables/useAppearance.js` 和 `web/src/config/appearance.js`。`web/src/router/index.js` 注册命名路由并处理页面标题和滚动。路由使用 hash 模式以支持静态预览，修改入口时保留现有路径和链接行为。
- `web/src/config/navigation.js` 统一管理模块入口。新增模块时，建立功能目录、注册命名路由，并为入口配置 `to` 和展示分组。`showOnHome` 控制首页展示，`cover` 是可选首页封面。筹备阶段省略 `to`，界面会显示「规划中」。
- 文章示例放在 `web/src/features/blog/posts.js`，按日期从新到旧维护。首页最近更新最多显示两篇，零篇时收起。首页首屏使用站名、两个入口和山湖图，图文卡片取自导航配置。

## 样式和资源

- `web/src/styles/global.css` 是全站 CSS 入口，集中维护 `--font-ui`、`--font-heading`、`--font-code`、`--color-*` 等变量。标题默认继承界面字体，代码块使用等宽字体。
- `web/src/styles/themes.css` 通过根元素的 `data-theme` 与 `data-color-mode` 覆盖主题变量。字体通过 `data-font` 和全局字体变量切换。页面布局和组件变体就近放在 Vue 文件的 `<style scoped>` 中。
- 表单控件、弹出层等成熟交互优先复用 Element Plus。小型、站点专属的页面布局和视觉效果继续自定义。对 Element Plus 控件按需引入，使用全站颜色变量统一外观。
- `web/src/composables/useAppearance.js` 统一应用并持久化风格、色调和字体。新增外观选项时，更新对应配置和全局 CSS，并保留现有本地偏好的兼容读取。
- 公共图片、图标和字体许可证放在 `web/public/`。需要由 Vite 按部署路径处理的网页字体放在 `web/src/assets/fonts/`，并从 CSS 以相对路径引入。源泉圆体只包含当前页面和设置面板使用的汉字。新增中文文案时补充字形子集，或通过字体栈使用系统回退。
- 界面文案使用简体中文。入口根据实际行为使用链接、按钮或普通内容，保留键盘焦点和可辨识的状态。

## 验证

- 前端在 `web/` 下用 `npm run dev` 启动开发预览，用 `npm run build` 验证生产构建。依赖尚未安装时可用 `npm ci`。
- 页面或主题改动要检查桌面和手机宽度。涉及首页、导航或文章时，顺着受影响的入口验证页面跳转，同时检查相关空状态和刷新后的行为。
