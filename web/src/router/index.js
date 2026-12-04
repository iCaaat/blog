import { createRouter, createWebHashHistory } from 'vue-router'
import HomeView from '../features/home/HomeView.vue'
import PostsView from '../features/blog/PostsView.vue'
import PostView from '../features/blog/PostView.vue'
import HubView from '../features/hub/HubView.vue'
import { posts } from '../features/blog/posts'

const router = createRouter({
  history: createWebHashHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', name: 'home', component: HomeView, meta: { nav: 'home' } },
    { path: '/posts', name: 'posts', component: PostsView, meta: { nav: 'posts', title: '文章归档' } },
    { path: '/posts/:slug', name: 'post', component: PostView, meta: { nav: 'posts' } },
    { path: '/hub', name: 'hub', component: HubView, meta: { nav: 'hub', title: '站点导航' } },
    {
      path: '/admin',
      component: () => import('../features/admin/AdminLayout.vue'),
      meta: { layout: 'admin' },
      children: [
        {
          path: '',
          name: 'admin-posts',
          component: () => import('../features/admin/AdminPostsView.vue'),
          meta: { title: '文章管理' },
        },
        {
          path: 'editor/:slug?',
          name: 'admin-editor',
          component: () => import('../features/admin/AdminEditorView.vue'),
          meta: { title: '文章编辑器' },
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
    if (to.path !== from.path) return { top: 0 }
  },
})

router.afterEach((route) => {
  const title = route.name === 'post'
    ? posts.find((post) => post.slug === route.params.slug)?.title ?? '文章未找到'
    : route.meta.title
  document.title = title ? `${title} · 山间来信` : '山间来信'
})

export default router
