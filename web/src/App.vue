<script setup>
import { ArrowUpRight, BookOpen } from '@lucide/vue'
import { RouterLink, RouterView } from 'vue-router'
import AppearanceSettings from './features/appearance/AppearanceSettings.vue'
const links = [
  { name: '首页', to: { name: 'home' } },
  { name: '文章', to: { name: 'posts' } },
  { name: '导航', to: { name: 'hub' } },
]

</script>

<template>
  <RouterView v-if="$route.meta.layout === 'admin' || $route.meta.layout === 'diary'" />
  <div v-else class="site-shell">
    <header class="site-header">
      <div class="container header-inner">
        <RouterLink class="wordmark" :to="{ name: 'home' }">
          <span class="wordmark-icon"><BookOpen :size="19" :stroke-width="1.65" /></span>
          <span>山间来信</span>
        </RouterLink>

        <nav class="site-nav" aria-label="主导航">
          <RouterLink
            v-for="link in links"
            :key="link.name"
            :to="link.to"
            custom
            v-slot="{ href, navigate }"
          >
            <a
              :href="href"
              :class="{ 'is-current': $route.meta.nav === link.to.name }"
              :aria-current="$route.name === link.to.name ? 'page' : $route.meta.nav === link.to.name ? 'location' : undefined"
              @click="navigate"
            >{{ link.name }}</a>
          </RouterLink>
        </nav>

        <AppearanceSettings />
      </div>
    </header>

    <main class="container site-main">
      <RouterView />
    </main>

    <footer class="site-footer">
      <div class="container footer-inner">
        <span>© {{ new Date().getFullYear() }} 山间来信</span>
        <RouterLink :to="{ name: 'hub' }">站点导航 <ArrowUpRight :size="14" /></RouterLink>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.site-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}
.site-main { flex: 1; }
.site-header {
  border-bottom: 1px solid var(--color-border);
  background: var(--color-header);
}
.header-inner {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 24px;
  min-height: 72px;
}
.wordmark {
  display: inline-flex;
  align-items: center;
  justify-self: start;
  gap: 11px;
  font-family: var(--font-heading);
  font-size: 19px;
  font-weight: 750;
  line-height: 1.3;
  letter-spacing: .09em;
  white-space: nowrap;
}
.wordmark-icon {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-brand);
  color: var(--color-on-accent);
  background: var(--color-accent);
}
.site-nav { display: flex; gap: 34px; align-self: stretch; }
.site-nav a {
  display: grid;
  position: relative;
  place-items: center;
  padding-inline: 4px;
  color: var(--color-muted);
  font-size: 14px;
  font-weight: 600;
}
.site-nav a:hover, .site-nav .is-current { color: var(--color-accent); }
.site-nav .is-current::after {
  position: absolute;
  inset: auto 0 -1px;
  height: 2px;
  background: var(--color-accent);
  content: '';
}
.site-footer { border-top: 1px solid var(--color-border); }
.footer-inner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  min-height: 70px;
  font-size: 13px;
  color: var(--color-muted);
}
.footer-inner a { display: flex; align-items: center; gap: 5px; color: var(--color-accent); }
.footer-inner a:hover { text-decoration: underline; }

@media (max-width: 680px) {
  .header-inner { grid-template-columns: 1fr auto; min-height: 0; gap: 0 10px; padding-top: 13px; }
  .wordmark { font-size: 17px; gap: 8px; }
  .wordmark-icon { width: 32px; height: 32px; }
  .site-nav { grid-column: 1 / -1; gap: 26px; min-height: 43px; margin-top: 4px; }
  .site-nav a { font-size: 13px; }
}
</style>
