import { BookOpen, Code, LayoutGrid, NotebookPen, PenTool, Shapes } from '@lucide/vue'

// 按展示顺序维护收藏。每条至少填写一个官网、官方下载链接或本站下载路径。
// 本站安装包放在 web/public/downloads/，例如 localDownloadPath: 'downloads/example.exe'。
export const resources = [
  {
    id: 'vscode',
    name: 'Visual Studio Code',
    category: '开发工具',
    description: '适合写代码和处理项目文件，内置终端和 Git 操作，常用工作可以在一个窗口里完成。',
    platforms: ['Windows', 'macOS', 'Linux'],
    icon: Code,
    downloadUrl: 'https://code.visualstudio.com/download',
  },
  {
    id: 'github-docs',
    name: 'GitHub Docs',
    category: '开发工具',
    description: '查 GitHub 的分支、Pull Request 或 Actions 用法，文档里有可跟着做的示例。',
    platforms: ['浏览器'],
    icon: BookOpen,
    websiteUrl: 'https://docs.github.com/zh',
  },
  {
    id: 'obsidian',
    name: 'Obsidian',
    category: '效率办公',
    description: '用本地 Markdown 文件写笔记，通过双向链接串起读书记录和项目想法。',
    platforms: ['Windows', 'macOS', 'Linux', 'iOS', 'Android'],
    icon: NotebookPen,
    downloadUrl: 'https://obsidian.md/download',
  },
  {
    id: 'notion',
    name: 'Notion',
    category: '效率办公',
    description: '适合把资料、待办清单和项目计划放在一起。需要整理进度时，可以把同一份数据切成看板。',
    platforms: ['Windows', 'macOS', '浏览器'],
    icon: LayoutGrid,
    downloadUrl: 'https://www.notion.com/desktop',
    websiteUrl: 'https://www.notion.com/',
  },
  {
    id: 'excalidraw',
    name: 'Excalidraw',
    category: '设计素材',
    description: '在浏览器里画手绘风格的流程图、架构草图和线框图，适合快速梳理思路。',
    platforms: ['浏览器'],
    icon: PenTool,
    websiteUrl: 'https://excalidraw.com/',
  },
  {
    id: 'iconify',
    name: 'Iconify',
    category: '设计素材',
    description: '集中搜索多个开源图标库，适合给网页或原型找图标，并查看各图标库的许可。',
    platforms: ['浏览器'],
    icon: Shapes,
    websiteUrl: 'https://icon-sets.iconify.design/',
  },
]
