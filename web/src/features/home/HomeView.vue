<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { ArrowRight, Compass } from '@lucide/vue'
import { RouterLink } from 'vue-router'
import ModuleCard from '../../components/ModuleCard.vue'
import { moduleGroups } from '../../config/navigation'
import PostRow from '../blog/components/PostRow.vue'
import { fetchPosts } from '../../api/posts.js'

const shortcuts = moduleGroups.flatMap(({ entries }) => entries.filter((entry) => entry.showOnHome))
const recentPosts = ref([])
const controller = new AbortController()
onMounted(async () => {
  try {
    recentPosts.value = (await fetchPosts({ size: 2, signal: controller.signal })).records
  } catch {
    // The home navigation remains available when the article API is unavailable.
  }
})
onUnmounted(() => controller.abort())
const heroImage = `${import.meta.env.BASE_URL}images/mountain-lake.jpg`
</script>

<template>
  <div class="home-page">
    <header class="home-hero">
      <div class="hero-copy">
        <h1>山间来信</h1>
        <div class="hero-actions">
          <RouterLink class="hero-button hero-primary" :to="{ name: 'posts' }">
            浏览文章 <ArrowRight :size="17" aria-hidden="true" />
          </RouterLink>
          <RouterLink class="hero-button hero-secondary" :to="{ name: 'hub' }">
            <Compass :size="17" aria-hidden="true" /> 站点导航
          </RouterLink>
        </div>
      </div>
      <img class="hero-image" :src="heroImage" alt="山峰和湖边小屋倒映在水面上" fetchpriority="high" />
    </header>

    <section v-if="shortcuts.length" class="home-shortcuts" aria-labelledby="shortcuts-heading">
      <div class="section-heading">
        <h2 id="shortcuts-heading">常用入口</h2>
        <RouterLink class="text-link" :to="{ name: 'hub' }">全部模块 <ArrowRight :size="16" aria-hidden="true" /></RouterLink>
      </div>
      <div class="shortcut-grid">
        <ModuleCard v-for="entry in shortcuts" :key="entry.id" :entry="entry" variant="cover" />
      </div>
    </section>

    <section v-if="recentPosts.length" class="home-recent" aria-labelledby="recent-heading">
      <div class="section-heading">
        <h2 id="recent-heading">最近更新</h2>
      </div>
      <ul class="post-list">
        <PostRow v-for="post in recentPosts" :key="post.slug" :post="post" />
      </ul>
    </section>
  </div>
</template>

<style scoped>
.home-page { padding-bottom: clamp(42px, 6vw, 80px); }
.home-hero {
  display: grid;
  grid-template-columns: minmax(0, .87fr) minmax(0, 1.13fr);
  align-items: center;
  gap: clamp(28px, 5vw, 76px);
  margin-block: 46px 56px;
}
.hero-copy::before {
  display: block;
  width: 38px;
  height: 2px;
  margin-bottom: 24px;
  background: var(--color-accent);
  content: '';
}
.hero-copy h1 {
  font-size: clamp(44px, 5.4vw, 78px);
  line-height: 1.15;
  letter-spacing: .055em;
}
.hero-actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 24px; }
.hero-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 43px;
  padding-inline: 14px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  font-size: 14px;
  font-weight: 700;
}
.hero-primary {
  border-color: var(--color-accent);
  color: var(--color-on-accent);
  background: var(--color-accent);
}
.hero-primary:hover { filter: brightness(1.12); }
.hero-secondary { color: var(--color-accent); background: var(--color-surface); }
.hero-secondary:hover { border-color: var(--color-accent); }
.hero-image {
  aspect-ratio: 1.61;
  border-radius: var(--radius-card);
  background: var(--color-image-placeholder);
  object-fit: cover;
  object-position: 50% 46%;
}
.home-shortcuts + .home-recent { margin-top: clamp(34px, 5vw, 60px); }
.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}
.section-heading h2 { font-size: clamp(23px, 2.5vw, 32px); }
.home-shortcuts .section-heading { padding-bottom: 14px; border-bottom: 1px solid var(--color-border); }
.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 210px), 1fr));
  gap: 20px;
}

@media (min-width: 960px) {
  .shortcut-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 680px) {
  .home-hero { grid-template-columns: 1fr; gap: 22px; margin-block: 30px 36px; }
  .hero-copy h1 { font-size: clamp(38px, 9.5vw, 52px); }
  .hero-copy::before { margin-bottom: 15px; }
  .hero-actions { margin-top: 15px; }
  .hero-image { aspect-ratio: 1.73; }
  .section-heading { margin-bottom: 12px; }
  .home-shortcuts .section-heading { padding-bottom: 10px; }
  .shortcut-grid { grid-template-columns: 1fr; gap: 12px; }
}
</style>
