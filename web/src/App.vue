<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ArrowRight,
  BookOpen,
  ChevronDown,
  FolderOpen,
  HeartPulse,
  Leaf,
  ListTodo,
  NotebookPen,
  Search,
  ShieldCheck,
  X,
} from '@lucide/vue'
import { ElPopover } from 'element-plus'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import AppearanceSettings from './features/appearance/AppearanceSettings.vue'
import ThemeAtmosphereCanvas from './features/appearance/ThemeAtmosphereCanvas.vue'
import FestiveGarland from './features/appearance/FestiveGarland.vue'
import { appearance } from './composables/useAppearance'
import { SITE_BRAND_NAME, SITE_BRAND_SUBTITLE } from './config/appearance'
import { moduleGroups } from './config/navigation'
import { fetchPosts } from './api/posts'

const route = useRoute()
const router = useRouter()

const links = [
  { key: 'home', name: '首页', to: { name: 'home' } },
  { key: 'posts', name: '文章', to: { name: 'posts' } },
  { key: 'hub', name: '导航', to: { name: 'hub' } },
]

const avatarQuickMenu = [
  { name: '待办事项', to: { name: 'todo' }, icon: ListTodo },
  { name: '写日记', to: { name: 'diary' }, icon: NotebookPen },
  { name: '个人文件', to: { name: 'files' }, icon: FolderOpen },
  { name: '健康档案', to: { name: 'health' }, icon: HeartPulse },
  { name: '管理后台', to: { name: 'admin-posts' }, icon: ShieldCheck },
]

const isStandaloneLayout = computed(() =>
  route.meta.layout === 'admin' ||
  route.meta.layout === 'diary' ||
  route.meta.layout === 'standalone',
)

const isChristmas = computed(() => appearance.theme === 'christmas')

// Sliding fluid indicator in the wide floating capsule nav
const navRef = ref(null)
const hoveredNavKey = ref(null)
const pillReady = ref(false)
const pillStyle = ref({ opacity: 0, transform: 'translateX(0px)', width: '0px' })

const activeNavKey = computed(() => route.meta.nav || '')
const targetNavKey = computed(() => hoveredNavKey.value || activeNavKey.value)

function syncNavPill(enableTransition = true) {
  const navEl = navRef.value
  if (!navEl || !targetNavKey.value) {
    pillStyle.value = { ...pillStyle.value, opacity: 0 }
    return
  }
  const targetEl = navEl.querySelector(`[data-nav-key="${targetNavKey.value}"]`)
  if (!targetEl) {
    pillStyle.value = { ...pillStyle.value, opacity: 0 }
    return
  }
  pillStyle.value = {
    opacity: 1,
    width: `${targetEl.offsetWidth}px`,
    transform: `translate3d(${targetEl.offsetLeft}px, 0, 0)`,
  }
  if (enableTransition && !pillReady.value) {
    requestAnimationFrame(() => {
      pillReady.value = true
    })
  }
}

function handleResize() {
  syncNavPill(true)
}

// Global Quick Search Modal & Avatar Popover
const avatarMenuOpen = ref(false)
const quickSearchOpen = ref(false)
const quickQuery = ref('')
const quickInputRef = ref(null)
const cachedPosts = ref([])
let postsFetched = false

const allSpaces = computed(() =>
  moduleGroups.flatMap((g) => g.entries.filter((e) => Boolean(e.to))),
)

const filteredSpaces = computed(() => {
  const q = quickQuery.value.trim().toLowerCase()
  if (!q) return allSpaces.value
  return allSpaces.value.filter(
    (e) => e.name.toLowerCase().includes(q) || (e.description ?? '').toLowerCase().includes(q),
  )
})

const filteredQuickPosts = computed(() => {
  const q = quickQuery.value.trim().toLowerCase()
  if (!q) return cachedPosts.value.slice(0, 4)
  return cachedPosts.value.filter(
    (p) => (p.title ?? '').toLowerCase().includes(q) || (p.category ?? '').toLowerCase().includes(q),
  )
})

async function openQuickSearch() {
  quickSearchOpen.value = true
  await nextTick()
  quickInputRef.value?.focus()
  if (!postsFetched) {
    try {
      const res = await fetchPosts({ size: 20 })
      cachedPosts.value = res.records ?? []
      postsFetched = true
    } catch {
      // Allow retrying on next open when backend recovers
    }
  }
}

function closeQuickSearch() {
  quickSearchOpen.value = false
  quickQuery.value = ''
}

function navigateFromModal(to) {
  closeQuickSearch()
  avatarMenuOpen.value = false
  router.push(to)
}

function onGlobalKeydown(event) {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    if (quickSearchOpen.value) closeQuickSearch()
    else openQuickSearch()
  } else if (event.key === 'Escape' && quickSearchOpen.value) {
    closeQuickSearch()
  }
}

watch(
  () => route.fullPath,
  async () => {
    hoveredNavKey.value = null
    avatarMenuOpen.value = false
    await nextTick()
    syncNavPill()
  },
)

watch([targetNavKey, () => appearance.font], async () => {
  await nextTick()
  syncNavPill()
})

onMounted(() => {
  syncNavPill(false)
  requestAnimationFrame(() => {
    pillReady.value = true
  })
  window.addEventListener('resize', handleResize)
  window.addEventListener('keydown', onGlobalKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  window.removeEventListener('keydown', onGlobalKeydown)
})
</script>

<template>
  <RouterView v-if="isStandaloneLayout" />

  <div v-else class="prism-shell" :class="[`theme--${appearance.theme}`, { 'is-christmas': isChristmas }]">
    <ThemeAtmosphereCanvas />

    <!-- Deep Aurora Emerald & Warm Amber Backdrop + Subtle Star Dust -->
    <div class="ambient-backdrop" aria-hidden="true">
      <span class="aura-orb aura-orb--emerald" />
      <span class="aura-orb aura-orb--amber" />
      <span class="aura-orb aura-orb--bottom" />
      <span class="ambient-stardust" />
    </div>

    <!-- Wide Container-Aligned Floating Glass Capsule Header -->
    <header class="dock-header">
      <div class="container dock-container">
        <div class="floating-dock">
          <!-- Left: Glowing Emblem + 栖光 / 个人数字花园 -->
          <RouterLink class="prism-brand" :to="{ name: 'home' }" :aria-label="`${SITE_BRAND_NAME} 首页`">
            <span class="prism-mark" aria-hidden="true">
              <svg viewBox="0 0 28 28" width="20" height="20" fill="none">
                <rect x="3.5" y="3.5" width="21" height="21" rx="7" stroke="currentColor" stroke-width="1.75" />
                <circle cx="14" cy="14" r="4.5" class="mark-core" fill="currentColor" />
              </svg>
            </span>
            <span class="brand-text-stack">
              <span class="prism-brand-name">{{ SITE_BRAND_NAME }}</span>
              <span class="prism-brand-sub">{{ SITE_BRAND_SUBTITLE }}</span>
            </span>
          </RouterLink>

          <!-- Center: Mint-Jade Illuminated Capsule Nav -->
          <nav
            ref="navRef"
            class="dock-nav"
            aria-label="主导航"
            @mouseleave="hoveredNavKey = null"
          >
            <span class="dock-sliding-pill" :class="{ 'is-ready': pillReady }" :style="pillStyle" aria-hidden="true" />
            <RouterLink
              v-for="link in links"
              :key="link.key"
              :to="link.to"
              custom
              v-slot="{ href, navigate }"
            >
              <a
                :href="href"
                :data-nav-key="link.key"
                class="dock-nav-link"
                :class="{ 'is-pill-target': targetNavKey === link.key }"
                :aria-current="$route.name === link.to.name ? 'page' : activeNavKey === link.key ? 'location' : undefined"
                @mouseenter="hoveredNavKey = link.key"
                @focus="hoveredNavKey = link.key"
                @blur="hoveredNavKey = null"
                @click="navigate"
              >
                {{ link.name }}
              </a>
            </RouterLink>
          </nav>

          <!-- Right: Display Settings + Circular Search + Sunset Landscape Avatar Dropdown -->
          <div class="dock-actions">
            <AppearanceSettings compact />

            <button
              type="button"
              class="dock-circle-btn"
              aria-label="快速查找 (Ctrl+K)"
              title="快速查找 (Ctrl+K)"
              @click="openQuickSearch"
            >
              <Search :size="15" aria-hidden="true" />
            </button>

            <ElPopover
              v-model:visible="avatarMenuOpen"
              :width="184"
              placement="bottom-end"
              trigger="click"
              :teleported="false"
              :show-arrow="false"
              popper-class="appearance-popover avatar-quick-popover"
            >
              <template #reference>
                <button
                  type="button"
                  class="avatar-menu-btn"
                  :aria-expanded="avatarMenuOpen"
                  aria-label="个人空间快捷入口"
                >
                  <span class="landscape-avatar" aria-hidden="true">
                    <svg viewBox="0 0 36 36" width="32" height="32">
                      <defs>
                        <linearGradient id="av-sky" x1="0" y1="0" x2="0.8" y2="1">
                          <stop offset="0%" stop-color="#174942" />
                          <stop offset="55%" stop-color="#5a7f63" />
                          <stop offset="100%" stop-color="#f2ba6b" />
                        </linearGradient>
                      </defs>
                      <circle cx="18" cy="18" r="18" fill="url(#av-sky)" />
                      <circle cx="22" cy="15" r="5" fill="#ffeaa8" />
                      <path d="M 0 26 L 11 18 L 21 23 L 30 17 L 36 21 L 36 36 L 0 36 Z" fill="#18453d" />
                      <path d="M 0 30 L 15 23 L 27 27 L 36 23 L 36 36 L 0 36 Z" fill="#0d2924" />
                    </svg>
                  </span>
                  <ChevronDown :size="13" class="avatar-caret" aria-hidden="true" />
                </button>
              </template>

              <div class="avatar-quick-list" role="menu">
                <button
                  v-for="item in avatarQuickMenu"
                  :key="item.name"
                  type="button"
                  role="menuitem"
                  class="avatar-quick-item"
                  @click="navigateFromModal(item.to)"
                >
                  <component :is="item.icon" :size="15" aria-hidden="true" />
                  <span>{{ item.name }}</span>
                  <ArrowRight :size="13" class="item-go" aria-hidden="true" />
                </button>
              </div>
            </ElPopover>
          </div>

          <!-- Interactive pluckable warm light garland in Christmas theme -->
          <FestiveGarland v-if="isChristmas" />
        </div>
      </div>
    </header>

    <main class="container prism-main">
      <RouterView />
    </main>

    <!-- 3-Column Minimal Footer -->
    <footer class="prism-footer">
      <div class="container prism-footer-inner">
        <span class="footer-mark">
          <i class="footer-dot" aria-hidden="true" />
          <span>© {{ new Date().getFullYear() }} {{ SITE_BRAND_NAME }}</span>
        </span>
        <div class="footer-quick-links">
          <RouterLink :to="{ name: 'posts' }">文章</RouterLink>
          <span aria-hidden="true">·</span>
          <RouterLink :to="{ name: 'hub' }">导航</RouterLink>
        </div>
        <span class="footer-motto">
          <Leaf :size="13" aria-hidden="true" />
          <span>用心记录 · 慢慢生长</span>
        </span>
      </div>
    </footer>

    <!-- Quick Command / Search Overlay -->
    <Transition name="quick-modal">
      <div v-if="quickSearchOpen" class="quick-modal-backdrop" @click.self="closeQuickSearch">
        <div class="aurora-card quick-modal-box" role="dialog" aria-label="快速跳转与搜索">
          <div class="quick-input-bar">
            <Search :size="16" class="quick-search-icon" aria-hidden="true" />
            <input
              ref="quickInputRef"
              v-model="quickQuery"
              type="search"
              placeholder="搜索空间模块或文章..."
              aria-label="搜索空间模块或文章"
            />
            <button
              type="button"
              class="quick-close-btn"
              aria-label="关闭搜索"
              @mousedown.prevent="closeQuickSearch"
              @click="closeQuickSearch"
            >
              <X :size="15" aria-hidden="true" />
            </button>
          </div>

          <div class="quick-results">
            <div v-if="filteredSpaces.length" class="quick-group">
              <div class="quick-group-title">空间入口</div>
              <button
                v-for="space in filteredSpaces"
                :key="space.id"
                type="button"
                class="quick-result-row"
                @click="navigateFromModal(space.to)"
              >
                <component :is="space.icon" :size="15" class="row-icon" aria-hidden="true" />
                <span class="row-name">{{ space.name }}</span>
                <span class="row-desc">{{ space.description }}</span>
                <ArrowRight :size="13" class="row-arrow" aria-hidden="true" />
              </button>
            </div>

            <div v-if="filteredQuickPosts.length" class="quick-group">
              <div class="quick-group-title">文章</div>
              <button
                v-for="post in filteredQuickPosts"
                :key="post.slug"
                type="button"
                class="quick-result-row"
                @click="navigateFromModal({ name: 'post', params: { slug: post.slug } })"
              >
                <BookOpen :size="15" class="row-icon" aria-hidden="true" />
                <span class="row-name">{{ post.title }}</span>
                <span v-if="post.category" class="row-tag">{{ post.category }}</span>
                <ArrowRight :size="13" class="row-arrow" aria-hidden="true" />
              </button>
            </div>
          </div>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.prism-shell {
  position: relative;
  isolation: isolate;
  display: flex;
  flex-direction: column;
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
  top: -110px;
  left: -4%;
  width: min(640px, 65vw);
  height: 440px;
  background: color-mix(in srgb, var(--color-accent) 20%, transparent);
}

.aura-orb--amber {
  top: 12%;
  right: -6%;
  width: min(560px, 58vw);
  height: 460px;
  background: color-mix(in srgb, var(--aurora-gold) 18%, transparent);
}

.aura-orb--bottom {
  bottom: -140px;
  left: 28%;
  width: min(620px, 64vw);
  height: 320px;
  background: color-mix(in srgb, var(--color-accent) 12%, transparent);
}

.ambient-stardust {
  position: absolute;
  inset: 0;
  background-image:
    radial-gradient(1.2px 1.2px at 14% 22%, rgb(255 244 214 / 36%), transparent),
    radial-gradient(1.5px 1.5px at 84% 18%, rgb(255 232 182 / 34%), transparent),
    radial-gradient(1.2px 1.2px at 91% 52%, rgb(255 232 182 / 28%), transparent),
    radial-gradient(1.3px 1.3px at 7% 68%, rgb(168 240 208 / 28%), transparent),
    radial-gradient(1px 1px at 52% 8%, rgb(255 248 228 / 26%), transparent);
}

.dock-header {
  position: sticky;
  top: 0;
  z-index: 40;
  padding-block: 12px 6px;
}

.prism-shell.is-christmas .dock-header {
  padding-bottom: 24px;
}

.dock-container {
  display: flex;
  justify-content: center;
}

.floating-dock {
  position: relative;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 16px;
  width: 100%;
  min-height: 60px;
  padding: 8px 14px 8px 16px;
  border-radius: 999px;
  background: var(--glass-bg);
  backdrop-filter: blur(22px) saturate(150%);
  -webkit-backdrop-filter: blur(22px) saturate(150%);
  border: 1px solid var(--glass-border);
  box-shadow:
    0 16px 38px -14px rgb(0 0 0 / 42%),
    inset 0 1px 0 rgb(255 255 255 / 12%);
  transition: border-radius 0.42s cubic-bezier(0.22, 1, 0.36, 1), border-color 0.3s ease;
}

.prism-shell.theme--manual .floating-dock {
  border-radius: 14px;
}

.prism-shell.theme--magazine .floating-dock {
  border-radius: 8px;
}

.prism-brand {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 11px;
  white-space: nowrap;
}

.prism-mark {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 11px;
  color: var(--color-accent);
  background: color-mix(in srgb, var(--color-accent) 14%, var(--color-accent-soft));
  border: 1px solid color-mix(in srgb, var(--color-accent) 32%, transparent);
  box-shadow: 0 0 16px color-mix(in srgb, var(--color-accent) 22%, transparent);
}

.prism-mark .mark-core {
  transform-origin: 14px 14px;
  transition: transform 0.25s ease;
}

.prism-brand:hover .mark-core {
  transform: scale(0.8);
}

.brand-text-stack {
  display: flex;
  flex-direction: column;
  line-height: 1.18;
}

.prism-brand-name {
  font-family: var(--font-heading);
  font-size: 16.5px;
  font-weight: 750;
  letter-spacing: 0.06em;
}

.prism-brand-sub {
  margin-top: 2px;
  font-size: 11px;
  color: var(--color-muted);
  letter-spacing: 0.04em;
}

.dock-nav {
  position: relative;
  justify-self: center;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--color-bg) 56%, transparent);
  border: 1px solid color-mix(in srgb, var(--color-border) 55%, transparent);
}

.dock-sliding-pill {
  position: absolute;
  top: 4px;
  bottom: 4px;
  left: 0;
  border-radius: 999px;
  background: var(--pill-highlight-bg);
  box-shadow: var(--pill-highlight-glow);
  pointer-events: none;
}

.dock-sliding-pill.is-ready {
  transition:
    transform 0.32s cubic-bezier(0.22, 1, 0.36, 1),
    width 0.32s cubic-bezier(0.22, 1, 0.36, 1),
    opacity 0.2s ease;
}

.dock-nav-link {
  position: relative;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 34px;
  padding: 0 20px;
  border-radius: 999px;
  color: var(--color-muted);
  font-size: 13.5px;
  font-weight: 700;
  transition: color 0.2s ease;
  white-space: nowrap;
}

.dock-nav-link:hover {
  color: var(--color-text);
}

.dock-nav-link.is-pill-target {
  color: var(--pill-highlight-text);
}

.dock-actions {
  justify-self: end;
  display: inline-flex;
  align-items: center;
  gap: 9px;
}

.dock-circle-btn {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid color-mix(in srgb, var(--color-accent) 24%, var(--color-border));
  background: color-mix(in srgb, var(--color-accent-soft) 65%, transparent);
  color: var(--color-text);
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease;
}

.dock-circle-btn:hover {
  border-color: var(--aurora-gold);
  color: var(--color-accent);
}

.avatar-menu-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 4px 2px 2px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  transition: color 0.2s ease;
}

.avatar-menu-btn:hover {
  color: var(--color-text);
}

.landscape-avatar {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  padding: 1px;
  background: var(--aurora-border-grad);
  box-shadow: 0 2px 10px rgb(0 0 0 / 28%);
}

.landscape-avatar svg {
  border-radius: 50%;
  display: block;
}

.avatar-caret {
  opacity: 0.75;
}

.avatar-quick-list {
  display: grid;
  gap: 3px;
}

.avatar-quick-item {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: var(--color-text);
  font-size: 13px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.18s ease, color 0.18s ease;
}

.avatar-quick-item:hover {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.item-go {
  opacity: 0.5;
}

.prism-main {
  flex: 1;
  padding-top: 8px;
}

.prism-footer {
  margin-top: auto;
  padding-block: 14px 22px;
}

.prism-footer-inner {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 16px;
  padding-top: 18px;
  border-top: 1px solid color-mix(in srgb, var(--color-border) 55%, transparent);
  color: var(--color-muted);
  font-size: 12.5px;
}

.footer-mark {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.footer-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #5ce6a0;
  box-shadow: 0 0 8px rgb(92 230 160 / 80%);
}

.footer-quick-links {
  justify-self: center;
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.footer-quick-links a:hover {
  color: var(--color-accent);
}

.footer-motto {
  justify-self: end;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  opacity: 0.88;
}

.quick-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 90;
  display: grid;
  justify-items: center;
  align-items: start;
  padding: min(12vh, 96px) 16px 24px;
  background: rgb(4 10 9 / 58%);
  backdrop-filter: blur(8px);
}

.quick-modal-box {
  width: min(520px, 100%);
  padding: 14px;
}

.quick-input-bar {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  border-radius: 12px;
  background: color-mix(in srgb, var(--color-bg) 65%, var(--color-surface));
  border: 1px solid var(--color-border);
}

.quick-search-icon {
  color: var(--color-accent);
  flex-shrink: 0;
}

.quick-input-bar input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  color: var(--color-text);
  font-size: 14px;
}

.quick-input-bar input::-webkit-search-cancel-button {
  display: none;
}

.quick-close-btn {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 7px;
  background: var(--color-accent-soft);
  color: var(--color-muted);
  cursor: pointer;
}

.quick-results {
  position: relative;
  z-index: 1;
  max-height: 320px;
  overflow-y: auto;
  margin-top: 10px;
  display: grid;
  gap: 10px;
}

.quick-group {
  display: grid;
  gap: 3px;
}

.quick-group-title {
  padding: 2px 8px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--color-muted);
}

.quick-result-row {
  display: grid;
  grid-template-columns: auto auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 9px 10px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--color-text);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.18s ease;
}

.quick-result-row:hover {
  background: var(--color-accent-soft);
}

.row-icon {
  color: var(--color-accent);
}

.row-name {
  font-weight: 650;
  white-space: nowrap;
}

.row-desc {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--color-muted);
}

.row-tag {
  justify-self: end;
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-accent);
  font-size: 11px;
}

.row-arrow {
  color: var(--color-muted);
}

.quick-modal-enter-active,
.quick-modal-leave-active {
  transition: opacity 0.2s ease;
}

.quick-modal-enter-from,
.quick-modal-leave-to {
  opacity: 0;
}

@media (max-width: 820px) {
  .floating-dock {
    grid-template-columns: auto 1fr auto;
    padding: 7px 10px 7px 12px;
    gap: 8px;
  }
  .prism-brand-sub {
    display: none;
  }
  .dock-nav-link {
    padding: 0 13px;
    font-size: 13px;
  }
}

@media (max-width: 600px) {
  .dock-header {
    padding-block: 10px 6px;
  }
  .floating-dock {
    padding: 5px 8px;
    gap: 6px;
    min-height: 50px;
  }
  .prism-mark {
    width: 30px;
    height: 30px;
    border-radius: 9px;
  }
  .prism-brand-name {
    display: none;
  }
  .dock-nav {
    gap: 2px;
    padding: 3px;
  }
  .dock-nav-link {
    height: 30px;
    padding: 0 10px;
    font-size: 12.5px;
  }
  .dock-actions {
    gap: 5px;
  }
  .dock-circle-btn {
    width: 30px;
    height: 30px;
  }
  .landscape-avatar {
    width: 30px;
    height: 30px;
  }
  .landscape-avatar svg {
    width: 28px;
    height: 28px;
  }
  .avatar-caret,
  .footer-motto {
    display: none;
  }
  .prism-footer-inner {
    grid-template-columns: 1fr auto;
  }
}
</style>
