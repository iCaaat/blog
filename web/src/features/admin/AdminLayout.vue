<script setup>
import { ArrowUpRight, FileText, Folder, Gamepad2, HeartPulse, KeyRound, Library, LogOut, NotebookPen, Settings2, SquarePen } from '@lucide/vue'
import { ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import AppearanceSettings from '../appearance/AppearanceSettings.vue'
import ChangePassword from './ChangePassword.vue'
import { adminSession } from './adminSession'
import { appearance } from '../../composables/useAppearance'
import { SITE_BRAND_NAME } from '../../config/appearance'

const links = [
  { label: '文章管理', name: 'admin-posts', icon: FileText },
  { label: '新建文章', name: 'admin-editor', icon: SquarePen },
  { label: '写日记', name: 'admin-diary', icon: NotebookPen },
  { label: '健康档案管理', name: 'admin-health', icon: HeartPulse },
  { label: '口令管理', name: 'admin-passcodes', icon: KeyRound },
  { label: 'AI 配置管理', name: 'admin-ai', icon: Settings2 },
  { label: 'Steam 配置', name: 'admin-steam', icon: Gamepad2 },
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
  <div class="admin-shell" :class="[`theme--${appearance.theme}`]">
    <div class="ambient-backdrop" aria-hidden="true">
      <span class="aura-orb aura-orb--emerald" />
      <span class="aura-orb aura-orb--amber" />
    </div>

    <header class="admin-dock-header">
      <div class="admin-container">
        <div class="admin-dock">
          <RouterLink class="admin-brand" :to="{ name: 'admin-posts' }">
            <span class="prism-mark" aria-hidden="true">
              <svg viewBox="0 0 28 28" width="19" height="19" fill="none">
                <rect x="3.5" y="3.5" width="21" height="21" rx="7" stroke="currentColor" stroke-width="1.75" />
                <circle cx="14" cy="14" r="4.5" fill="currentColor" />
              </svg>
            </span>
            <span class="brand-name">{{ SITE_BRAND_NAME }}</span>
            <span class="brand-area">管理区</span>
          </RouterLink>
          <div class="admin-header-actions">
            <RouterLink class="text-link" :to="{ name: 'home' }">返回博客 <ArrowUpRight :size="15" aria-hidden="true" /></RouterLink>
            <ChangePassword />
            <button class="text-link logout-button" type="button" @click="logout"><LogOut :size="15" aria-hidden="true" /> 退出</button>
            <AppearanceSettings compact />
          </div>
        </div>
      </div>
    </header>

    <div class="admin-container admin-layout">
      <nav class="aurora-card admin-sidebar" aria-label="管理区导航">
        <RouterLink
          v-for="link in links"
          :key="link.name"
          :to="{ name: link.name, params: link.params }"
          :class="{ 'is-current': $route.name === link.name }"
        >
          <component :is="link.icon" :size="16" aria-hidden="true" />
          <span>{{ link.label }}</span>
        </RouterLink>
      </nav>
      <main class="admin-main">
        <div class="admin-surface">
          <RouterView />
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.admin-shell {
  position: relative;
  isolation: isolate;
  min-height: 100vh;
}

.ambient-backdrop {
  position: fixed;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
  z-index: -1;
}

.aura-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(110px);
  transition: background-color 0.8s ease;
}

.aura-orb--emerald {
  top: -120px;
  left: -4%;
  width: min(640px, 65vw);
  height: 440px;
  background: color-mix(in srgb, var(--color-accent) 18%, transparent);
}

.aura-orb--amber {
  top: 18%;
  right: -6%;
  width: min(540px, 58vw);
  height: 420px;
  background: color-mix(in srgb, var(--aurora-gold) 16%, transparent);
}

.admin-container {
  width: min(1260px, calc(100% - 48px));
  margin-inline: auto;
}

.admin-dock-header {
  position: sticky;
  top: 0;
  z-index: 40;
  padding-block: 12px 6px;
}

.admin-dock {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 16px;
  min-height: 58px;
  padding: 8px 14px 8px 16px;
  border-radius: 999px;
  background: var(--glass-bg, var(--color-surface));
  backdrop-filter: blur(22px) saturate(150%);
  -webkit-backdrop-filter: blur(22px) saturate(150%);
  border: 1px solid var(--glass-border, var(--color-border));
  box-shadow:
    0 16px 38px -14px rgb(0 0 0 / 34%),
    inset 0 1px 0 rgb(255 255 255 / 12%);
  transition: border-radius 0.35s cubic-bezier(0.22, 1, 0.36, 1), border-color 0.3s ease;
}

.admin-shell.theme--manual .admin-dock {
  border-radius: 14px;
}

.admin-shell.theme--magazine .admin-dock {
  border-radius: 8px;
}

.admin-brand,
.admin-header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.admin-header-actions {
  flex-wrap: wrap;
}

.logout-button {
  border: 0;
  padding: 0;
  background: transparent;
  font: inherit;
  cursor: pointer;
}

.admin-brand {
  gap: 10px;
  white-space: nowrap;
}

.prism-mark {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  color: var(--color-accent);
  background: color-mix(in srgb, var(--color-accent) 14%, var(--color-accent-soft));
  border: 1px solid color-mix(in srgb, var(--color-accent) 32%, transparent);
  box-shadow: 0 0 14px color-mix(in srgb, var(--color-accent) 20%, transparent);
}

.brand-name {
  font-family: var(--font-heading);
  font-size: 16px;
  font-weight: 750;
  letter-spacing: 0.06em;
}

.brand-area {
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.03em;
}

.admin-layout {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  gap: clamp(16px, 2.6vw, 28px);
  padding-block: 20px 64px;
  align-items: start;
}

.admin-sidebar {
  position: sticky;
  top: 86px;
  display: grid;
  gap: 4px;
  padding: 10px;
  border-radius: var(--bento-radius, 16px);
}

.admin-sidebar a {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 40px;
  padding: 8px 12px;
  border-radius: 10px;
  color: var(--color-muted);
  font-size: 13.5px;
  font-weight: 600;
  transition: background-color 0.18s ease, color 0.18s ease;
}

.admin-sidebar a:hover {
  background: color-mix(in srgb, var(--color-accent-soft) 72%, transparent);
  color: var(--color-text);
}

.admin-sidebar .is-current,
.admin-sidebar .is-current:hover {
  background: var(--pill-highlight-bg);
  color: var(--pill-highlight-text);
  box-shadow: var(--pill-highlight-glow);
  font-weight: 700;
}

.admin-main {
  min-width: 0;
}

.admin-surface {
  border: 1px solid var(--color-border);
  border-radius: var(--bento-radius, 16px);
  background: color-mix(in srgb, var(--color-surface) 88%, transparent);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  padding: clamp(18px, 2.6vw, 30px);
  box-shadow: 0 18px 42px -24px rgb(0 0 0 / 32%);
}

@media (max-width: 860px) {
  .admin-container { width: calc(100% - 28px); }
  .admin-layout { grid-template-columns: 1fr; gap: 14px; padding-block: 14px 44px; }
  .admin-sidebar {
    position: static;
    display: flex;
    flex-wrap: wrap;
    gap: 5px;
    padding: 8px;
  }
  .admin-sidebar a { padding: 7px 11px; min-height: 36px; gap: 6px; font-size: 13px; }
  .admin-sidebar a svg { width: 14px; height: 14px; }
}

@media (max-width: 520px) {
  .admin-dock { border-radius: 18px; padding: 10px 12px; }
  .admin-header-actions { gap: 8px; font-size: 12px; }
  .admin-header-actions .text-link { font-size: 12px; }
  .brand-area { display: none; }
}
</style>
