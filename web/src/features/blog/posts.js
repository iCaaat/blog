const images = `${import.meta.env.BASE_URL}images`

export const posts = [
  {
    slug: 'a-place-for-each-page',
    title: '给 Vue 项目留一个清晰的入口',
    date: '2026-11-28',
    category: '技术',
    excerpt: '从路由和页面结构开始，给还在生长的项目留出扩展空间。',
    image: `${images}/coding-desk.jpg`,
    imageAlt: '桌面上的笔记本电脑与显示器',
    sections: [
      {
        id: 'routes',
        title: '先给每个页面一个地址',
        paragraphs: [
          '做一个小站时，我会先写下几个常用地址：首页是读者进来的地方，归档用来找旧文章，导航页则收纳其他入口。想清楚每个地址回应的是哪种访问需求，组件的边界也就清楚了。',
          '给路由取名后，页面里就可以用名字生成链接。以后调整 URL，改动集中在路由表里，文章卡片仍然能找到自己的详情页。',
        ],
        code: "const routes = [\n  { path: '/', name: 'home', component: HomeView },\n  { path: '/posts/:slug', name: 'post', component: PostView },\n  { path: '/hub', name: 'hub', component: HubView },\n]",
      },
      {
        id: 'navigation',
        title: '把导航入口写成数据',
        paragraphs: [
          '导航页真正需要的是名称、说明和链接。把这些信息放在一份配置里，页面只负责把它们排出来。新增一个入口时，先注册路由，再补上这一条配置。',
          '对仍在规划的页面，入口也可以只显示名称和状态。等页面可以使用，再给它补上链接。',
        ],
      },
      {
        id: 'review',
        title: '从读者会走的路径检查',
        paragraphs: [
          '做完后，我习惯从首页点进文章，再沿着目录往下读。最后复制详情页的地址，在新标签页打开一次。刷新、返回和直接访问都走通，才算把页面接好了。',
        ],
      },
    ],
  },
  {
    slug: 'notes-on-a-small-habit',
    title: '把笔记写得小一点',
    date: '2026-11-19',
    category: '随笔',
    excerpt: '从一段值得记住的话开始，给平常的想法找一个落脚处。',
    image: `${images}/notebook.jpg`,
    imageAlt: '手写笔记的桌面',
    sections: [
      {
        id: 'one-thought',
        title: '从一个念头开始',
        paragraphs: [
          '读完一篇长文，有时真正留下的只是一句话。把它抄下来，再加上我为什么停在那一行，就已经是一条笔记了。',
        ],
      },
      {
        id: 'find-it-again',
        title: '给以后留一个线索',
        paragraphs: [
          '写完时补一个日期和一个关键词。过了一阵子，想法可能变了，找到当时的原文和那一刻的判断仍然值得。',
        ],
      },
    ],
  },
  {
    slug: 'slow-morning-in-the-woods',
    title: '在林间走一个早晨',
    date: '2026-10-26',
    category: '生活',
    excerpt: '秋天的一个早晨，沿着林道慢慢走，记下听见和看见的东西。',
    image: `${images}/forest.jpg`,
    imageAlt: '阳光穿过树林照在林间小径上',
    sections: [
      {
        id: 'trail',
        title: '刚进林子',
        paragraphs: [
          '清晨的林道还有点湿。走过转弯时，风把树上的水滴吹下来，落在外套上。往前几步，脚下的碎石声就被厚厚的落叶盖住了。',
        ],
      },
      {
        id: 'light',
        title: '等一束光',
        paragraphs: [
          '我在坡上坐了一会儿。阳光从树干间移过去，照亮一小片蕨叶。下次再来，想带本薄薄的速写簿，看看能不能把那片光画下来。',
        ],
      },
    ],
  },
  {
    slug: 'css-color-tokens',
    title: '整理一遍页面的颜色变量',
    date: '2025-12-07',
    category: '技术',
    excerpt: '从背景、正文和强调色开始，把颜色按用途归到一起。',
    image: `${images}/coding-desk.jpg`,
    imageAlt: '桌面上的笔记本电脑与显示器',
    sections: [
      {
        id: 'purpose',
        title: '按用途命名',
        paragraphs: [
          '在 CSS 里，我会把页面背景、正文和强调色分别命名。换一套风格时，只要改对应的变量，新颜色就能用在相同的位置。',
        ],
        code: '.site-shell {\n  --surface: #fffdf7;\n  --ink: #222920;\n  --accent: #315443;\n}',
      },
    ],
  },
]
