import { createRouter, createWebHashHistory } from 'vue-router'
import HomeView from '../features/home/HomeView.vue'
import PostsView from '../features/blog/PostsView.vue'
import PostView from '../features/blog/PostView.vue'
import HubView from '../features/hub/HubView.vue'
import { adminSession } from '../features/admin/adminSession.js'
import { adminDestination } from '../features/admin/adminDestination.js'
import { currentBrandName } from '../composables/useAppearance.js'

const router = createRouter({
  history: createWebHashHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', name: 'home', component: HomeView, meta: { nav: 'home' } },
    { path: '/posts', name: 'posts', component: PostsView, meta: { nav: 'posts', title: '文章归档' } },
    { path: '/posts/:slug', name: 'post', component: PostView, meta: { nav: 'posts' } },
    { path: '/hub', name: 'hub', component: HubView, meta: { nav: 'hub', title: '站点导航' } },
    {
      path: '/learning',
      name: 'learning',
      component: () => import('../features/learning/LearningView.vue'),
      meta: { nav: 'hub', title: 'AI 学习', requiresAdmin: true },
    },
    {
      path: '/diary',
      name: 'diary',
      component: () => import('../features/diary/DiaryView.vue'),
      meta: { nav: 'hub', layout: 'diary', title: '林间手记 · 日记' },
    },
    {
      path: '/health',
      name: 'health',
      component: () => import('../features/health/HealthView.vue'),
      meta: { nav: 'hub', title: '健康档案' },
    },
    {
      path: '/todo',
      name: 'todo',
      component: () => import('../features/todo/TodoView.vue'),
      meta: { nav: 'hub', title: '待办事项' },
    },
    {
      path: '/steam',
      name: 'steam',
      component: () => import('../features/steam/SteamView.vue'),
      meta: { nav: 'hub', title: 'Steam 游戏库' },
    },
    {
      path: '/resources',
      name: 'resources',
      component: () => import('../features/resources/ResourcesView.vue'),
      meta: { nav: 'hub', title: '工具收藏' },
    },
    {
      path: '/files',
      name: 'files',
      component: () => import('../features/files/FilesView.vue'),
      meta: { nav: 'hub', title: '个人文件', requiresAdmin: true },
    },
    {
      path: '/admin',
      component: () => import('../features/admin/AdminLayout.vue'),
      meta: { layout: 'admin', requiresAdmin: true },
      children: [
        {
          path: '',
          name: 'admin-posts',
          component: () => import('../features/admin/AdminPostsView.vue'),
          meta: { title: '文章管理' },
        },
        {
          path: 'diary',
          name: 'admin-diary',
          component: () => import('../features/diary/AdminDiaryView.vue'),
          meta: { title: '写日记' },
        },
        {
          path: 'health',
          name: 'admin-health',
          component: () => import('../features/health/AdminHealthView.vue'),
          meta: { title: '健康档案管理' },
        },
        {
          path: 'passcodes',
          alias: 'diary-passcodes',
          name: 'admin-passcodes',
          component: () => import('../features/passcodes/AdminPasscodesView.vue'),
          meta: { title: '口令管理' },
        },
        {
          path: 'ai',
          name: 'admin-ai',
          component: () => import('../features/ai/AdminAiView.vue'),
          meta: { title: 'AI 配置管理' },
        },
        {
          path: 'steam',
          name: 'admin-steam',
          component: () => import('../features/steam/AdminSteamView.vue'),
          meta: { title: 'Steam 配置' },
        },
        {
          path: 'editor/:id?',
          name: 'admin-editor',
          component: () => import('../features/admin/AdminEditorView.vue'),
          meta: { title: '文章编辑器' },
        },
        {
          path: 'files',
          name: 'admin-files',
          component: () => import('../features/files/AdminFilesView.vue'),
          meta: { title: '个人文件管理' },
        },
        {
          path: 'resources',
          name: 'admin-resources',
          component: () => import('../features/resources/AdminResourcesView.vue'),
          meta: { title: '工具收藏管理' },
        },
      ],
    },
    {
      path: '/admin/login',
      name: 'admin-login',
      component: () => import('../features/admin/AdminLoginView.vue'),
      meta: { layout: 'admin', title: '管理区登录' },
    },
    { path: '/:pathMatch(.*)*', redirect: { name: 'home' } },
  ],
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) {
      const heading = document.getElementById(to.hash.slice(1))
      if (heading) return { el: heading, top: 32 }
    }
    if (to.path !== from.path || (to.name === 'diary' && to.query.date !== from.query.date)) return { top: 0 }
  },
})

router.beforeEach(async (to, from) => {
  if (to.name === 'admin-login' && !from.meta.requiresAdmin) {
    try {
      if (await adminSession.restore()) return adminDestination(router, to.query.redirect)
    } catch {
      // Keep the login form available when the session service is unreachable.
    }
  }
  if (!to.meta.requiresAdmin) return true
  try {
    if (await adminSession.restore()) return true
  } catch {
    // The login page handles a new sign-in when the session cannot be restored.
  }
  return { name: 'admin-login', query: { redirect: to.fullPath } }
})

router.afterEach((route) => {
  if (route.meta.standaloneTitle) {
    document.title = route.meta.standaloneTitle
    return
  }
  const brand = currentBrandName()
  const title = route.name === 'post' ? '文章' : route.meta.title
  document.title = title ? `${title} · ${brand}` : brand
})

export default router
