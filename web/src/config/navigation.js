import { BookOpen, FileText, FolderOpen, Library, NotebookPen } from '@lucide/vue'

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
