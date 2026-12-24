<script setup>
import { ArrowUpRight, BookOpen, FileText, Folder, HeartPulse, KeyRound, Library, LogOut, NotebookPen, Settings2, SquarePen } from '@lucide/vue'
import { ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import { RouterLink, RouterView } from 'vue-router'
import AppearanceSettings from '../appearance/AppearanceSettings.vue'
import ChangePassword from './ChangePassword.vue'
import { adminSession } from './adminSession'
import { useRouter } from 'vue-router'

const links = [
  { label: '文章管理', name: 'admin-posts', icon: FileText },
  { label: '新建文章', name: 'admin-editor', icon: SquarePen },
  { label: '写日记', name: 'admin-diary', icon: NotebookPen },
  { label: '健康档案管理', name: 'admin-health', icon: HeartPulse },
  { label: '口令管理', name: 'admin-passcodes', icon: KeyRound },
  { label: 'AI 配置管理', name: 'admin-ai', icon: Settings2 },
  { label: '个人文件', name: 'admin-files', icon: Folder },
  { label: '工具收藏', name: 'admin-resources', icon: Library },
]
const router = useRouter()
async function logout() {
  const navigation = await router.replace({ name: 'admin-login' })
  if (navigation) return
  try {
    await adminSession.logout()
  } catch {
    ElMessage.warning('退出请求失败，服务器会话可能仍有效。')
  }
}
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
          <ChangePassword />
          <button class="text-link logout-button" type="button" @click="logout"><LogOut :size="15" aria-hidden="true" /> 退出</button>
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
.logout-button { border: 0; padding: 0; background: transparent; font: inherit; cursor: pointer; }
.admin-header-inner { justify-content: space-between; min-height: 70px; flex-wrap: wrap; padding-block: 10px; }
.admin-header-actions { flex-wrap: wrap; }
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
  .admin-header-inner { gap: 7px 16px; }
  .admin-header-actions { gap: 8px; font-size: 12px; }
  .admin-header-actions .text-link { font-size: 12px; }
  .brand-separator, .brand-area { display: none; }
}
</style>
