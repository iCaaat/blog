<script setup>
import { ArrowUpRight, BookOpen, FileText, LogIn, SquarePen } from '@lucide/vue'
import { RouterLink, RouterView } from 'vue-router'
import AppearanceSettings from '../appearance/AppearanceSettings.vue'
import { sampleArticles } from './sampleArticles'

const links = [
  { label: '文章管理', name: 'admin-posts', icon: FileText },
  { label: '编辑器预览', name: 'admin-editor', params: { slug: sampleArticles[0].slug }, icon: SquarePen },
  { label: '登录页预览', name: 'admin-login', icon: LogIn },
]
</script>

<template>
  <div class="admin-shell">
    <header class="admin-header">
      <div class="admin-container admin-header-inner">
        <RouterLink class="admin-brand" :to="{ name: 'admin-posts' }">
          <span class="brand-icon"><BookOpen :size="18" aria-hidden="true" /></span>
          <span>山间来信<span class="brand-separator" aria-hidden="true">/</span><span class="brand-area">管理区</span></span>
        </RouterLink>
        <div class="admin-header-actions">
          <RouterLink class="text-link" :to="{ name: 'home' }">返回博客 <ArrowUpRight :size="15" aria-hidden="true" /></RouterLink>
          <AppearanceSettings />
        </div>
      </div>
    </header>

    <div class="admin-container admin-layout">
      <nav class="admin-nav" aria-label="管理区导航">
        <RouterLink
          v-for="link in links"
          :key="link.name"
          :to="{ name: link.name, params: link.params }"
          :class="{ 'is-current': $route.name === link.name }"
        >
          <component :is="link.icon" :size="17" aria-hidden="true" />
          {{ link.label }}
        </RouterLink>
      </nav>
      <main class="admin-main"><RouterView /></main>
    </div>
  </div>
</template>

<style scoped>
.admin-shell { min-height: 100vh; }
.admin-container { width: min(1240px, calc(100% - 64px)); margin-inline: auto; }
.admin-header {
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface);
}
.admin-header-inner, .admin-header-actions, .admin-brand {
  display: flex;
  align-items: center;
  gap: 14px;
}
.admin-header-inner { justify-content: space-between; min-height: 70px; }
.admin-brand { gap: 10px; font-size: 15px; font-weight: 750; white-space: nowrap; }
.brand-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: var(--radius-brand);
  background: var(--color-accent);
  color: var(--color-on-accent);
}
.brand-separator { margin-inline: 8px; color: var(--color-muted); }
.brand-area { color: var(--color-muted); font-weight: 550; }
.admin-layout {
  display: grid;
  grid-template-columns: 170px minmax(0, 1fr);
  gap: clamp(20px, 4vw, 56px);
  padding-block: 44px 68px;
}
.admin-nav { display: grid; align-self: start; gap: 5px; }
.admin-nav a {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 42px;
  padding: 9px 12px;
  border-radius: 6px;
  color: var(--color-muted);
  font-size: 14px;
}
.admin-nav a:hover, .admin-nav .is-current {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.admin-nav .is-current { font-weight: 750; }
.admin-main { min-width: 0; }

@media (max-width: 760px) {
  .admin-container { width: calc(100% - 32px); }
  .admin-layout { grid-template-columns: 1fr; gap: 24px; padding-block: 17px 42px; }
  .admin-nav { display: flex; flex-wrap: wrap; gap: 4px; }
  .admin-nav a { padding-inline: 7px; min-height: 36px; gap: 5px; font-size: 13px; }
  .admin-nav a svg { width: 14px; }
}
@media (max-width: 480px) {
  .admin-header-inner { flex-wrap: wrap; padding-block: 10px; gap: 7px 16px; }
  .admin-header-actions { gap: 8px; }
  .admin-header-actions .text-link { font-size: 12px; }
  .brand-separator, .brand-area { display: none; }
}
</style>
