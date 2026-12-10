-- 固定 ID 允许重复执行，保留后台对已有条目的编辑与隐藏状态。
INSERT INTO blog.tool_resources
    (id, name, type, category, description, platforms, website_url, download_url, visible)
VALUES
    ('99da04bf-7fcc-4a08-bdb8-d26921431dd1', 'Visual Studio Code', 'SOFTWARE', '开发工具',
     '适合写代码和处理项目文件，内置终端和 Git 操作，常用工作可以在一个窗口里完成。',
     'Windows, macOS, Linux', NULL, 'https://code.visualstudio.com/download', TRUE),
    ('99da04bf-7fcc-4a08-bdb8-d26921431dd2', 'GitHub Docs', 'WEB', '开发工具',
     '查 GitHub 的分支、Pull Request 或 Actions 用法，文档里有可跟着做的示例。',
     '浏览器', 'https://docs.github.com/zh', NULL, TRUE),
    ('99da04bf-7fcc-4a08-bdb8-d26921431dd3', 'Obsidian', 'SOFTWARE', '效率办公',
     '用本地 Markdown 文件写笔记，通过双向链接串起读书记录和项目想法。',
     'Windows, macOS, Linux, iOS, Android', NULL, 'https://obsidian.md/download', TRUE),
    ('99da04bf-7fcc-4a08-bdb8-d26921431dd4', 'Notion', 'SOFTWARE', '效率办公',
     '适合把资料、待办清单和项目计划放在一起。需要整理进度时，可以把同一份数据切成看板。',
     'Windows, macOS, 浏览器', 'https://www.notion.com/', 'https://www.notion.com/desktop', TRUE),
    ('99da04bf-7fcc-4a08-bdb8-d26921431dd5', 'Excalidraw', 'WEB', '设计素材',
     '在浏览器里画手绘风格的流程图、架构草图和线框图，适合快速梳理思路。',
     '浏览器', 'https://excalidraw.com/', NULL, TRUE),
    ('99da04bf-7fcc-4a08-bdb8-d26921431dd6', 'Iconify', 'WEB', '设计素材',
     '集中搜索多个开源图标库，适合给网页或原型找图标，并查看各图标库的许可。',
     '浏览器', 'https://icon-sets.iconify.design/', NULL, TRUE)
ON DUPLICATE KEY UPDATE id = id;
