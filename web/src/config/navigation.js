import { BookOpen, Brain, FileText, FolderOpen, Gamepad2, HeartPulse, Library, ListTodo, NotebookPen } from '@lucide/vue'

const images = `${import.meta.env.BASE_URL}images`

export const moduleGroups = [
  {
    title: '公共内容',
    entries: [
      {
        id: 'blog',
        name: '博客文章',
        description: '浏览技术笔记、阅读随笔和生活记录。',
        icon: BookOpen,
        cover: `${images}/coding-desk.jpg`,
        to: { name: 'posts' },
        featured: true,
        showOnHome: true,
      },
      {
        id: 'diary',
        name: '日记',
        description: '翻开林间手记，按月份读日常短记。',
        icon: NotebookPen,
        to: { name: 'diary' },
      },
      {
        id: 'resources',
        name: '工具收藏',
        description: '按用途查找好用的软件和网页。',
        icon: Library,
        to: { name: 'resources' },
      },
    ],
  },
  {
    title: '个人工具',
    entries: [
      {
        id: 'health',
        name: '健康档案',
        description: '按时间查看个人药历，需要访问口令。',
        icon: HeartPulse,
        to: { name: 'health' },
      },
      {
        id: 'todo',
        name: '待办事项',
        description: '三级待办清单、分组提醒与工作日历，需要访问口令。',
        icon: ListTodo,
        to: { name: 'todo' },
      },
      {
        id: 'steam',
        name: 'Steam 游戏库',
        description: '查看账号游戏数据、多区实时查价与关注盯价清单，需要访问口令。',
        icon: Gamepad2,
        to: { name: 'steam' },
      },
      {
        id: 'learning',
        name: 'AI 学习',
        description: '学习 Spring AI 的基础模型调用。',
        icon: Brain,
        to: { name: 'learning' },
      },
      {
        id: 'docs',
        name: '个人文档',
        description: '集中整理读书笔记、项目资料和常用文档。',
        icon: FileText,
        cover: `${images}/notebook.jpg`,
        showOnHome: true,
      },
      {
        id: 'files',
        name: '个人文件',
        description: '登录后浏览和下载个人文件。',
        icon: FolderOpen,
        cover: `${images}/forest.jpg`,
        to: { name: 'files' },
        showOnHome: true,
      },
    ],
  },
]
