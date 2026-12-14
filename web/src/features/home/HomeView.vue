<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { ArrowRight, Compass, Feather, LayoutGrid } from '@lucide/vue'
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
      <img class="hero-image" :src="heroImage" alt="山峰和湖边小屋倒映在水面上" fetchpriority="high" />
      <svg class="postmark" viewBox="0 0 150 92" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true">
        <circle cx="104" cy="46" r="43" />
        <circle cx="104" cy="46" r="38" stroke-dasharray="2 3" />
        <circle cx="116" cy="31" r="6" />
        <path d="M74 54l22-28 13 18 7-5 17 15H74zm13-16 7 1 4-4 5 2M109 44l-8 10M82 60h44m-36 6h28" />
        <path d="M2 38c21-15 34 13 60-2M2 46c21-15 34 13 59-2M2 54c21-15 34 13 60-2" />
      </svg>
      <div class="hero-copy">
        <h1>山间来信</h1>
        <p>写写代码，读读书，记下寻常日子。</p>
        <div class="hero-actions">
          <RouterLink class="hero-button hero-primary" :to="{ name: 'posts' }">
            浏览文章 <ArrowRight :size="17" aria-hidden="true" />
          </RouterLink>
          <RouterLink class="hero-button hero-secondary" :to="{ name: 'hub' }">
            <Compass :size="17" aria-hidden="true" /> 站点导航
          </RouterLink>
        </div>
      </div>
    </header>

    <section v-if="recentPosts.length" class="home-recent" aria-labelledby="recent-heading">
      <div class="section-heading">
        <h2 id="recent-heading"><Feather :size="21" aria-hidden="true" />最近更新</h2>
        <RouterLink class="text-link" :to="{ name: 'posts' }">全部文章 <ArrowRight :size="16" aria-hidden="true" /></RouterLink>
      </div>
      <ul class="recent-list">
        <PostRow v-for="post in recentPosts" :key="post.slug" :post="post" preview />
      </ul>
    </section>

    <section v-if="shortcuts.length" class="home-shortcuts" aria-labelledby="shortcuts-heading">
      <div class="section-heading">
        <h2 id="shortcuts-heading"><LayoutGrid :size="21" aria-hidden="true" />常用入口</h2>
        <RouterLink class="text-link" :to="{ name: 'hub' }">全部模块 <ArrowRight :size="16" aria-hidden="true" /></RouterLink>
      </div>
      <div class="shortcut-grid">
        <ModuleCard v-for="entry in shortcuts" :key="entry.id" :entry="entry" variant="cover" />
      </div>
    </section>
  </div>
</template>

<style scoped>
.home-page { padding-block: clamp(18px, 2vw, 28px) clamp(44px, 6vw, 80px); }
.home-hero {
  position: relative;
  isolation: isolate;
  display: grid;
  align-items: end;
  min-height: clamp(350px, 33vw, 436px);
  padding: clamp(32px, 4.6vw, 62px);
  overflow: hidden;
  border-radius: var(--radius-card);
  color: #fffdf5;
  background: #22392f;
}
.hero-image, .home-hero::after {
  position: absolute;
  inset: 0;
  height: 100%;
  z-index: -1;
}
.hero-image { object-fit: cover; object-position: 50% 81%; }
.home-hero::after {
  content: '';
  background: linear-gradient(90deg, rgb(10 31 26 / 64%), transparent 68%),
              linear-gradient(0deg, rgb(6 24 22 / 30%), transparent 72%);
}
.postmark {
  position: absolute;
  width: clamp(100px, 11vw, 146px);
  top: 8%;
  right: 3%;
  transform: rotate(12deg);
  opacity: .8;
}
.hero-copy h1 { font-size: clamp(52px, 5.3vw, 74px); line-height: 1.2; letter-spacing: .09em; }
.hero-copy p { margin-top: 12px; font-size: 17px; letter-spacing: .07em; }
.hero-actions { display: flex; flex-wrap: wrap; gap: 14px; margin-top: 30px; }
.hero-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 44px;
  padding-inline: 20px;
  border: 1px solid rgb(255 253 245 / 66%);
  border-radius: 6px;
  font-size: 14px;
  font-weight: 700;
}
.hero-button:focus-visible { outline-color: #fff; }
.hero-primary { color: #1f3b2e; background: #fffdf5; }
.hero-primary:hover { background: #e1ebde; }
.hero-secondary { background: rgb(10 31 26 / 32%); }
.hero-secondary:hover { background: rgb(10 31 26 / 70%); }

.home-page section { margin-top: clamp(32px, 3.5vw, 48px); }
.section-heading, .section-heading h2 { display: flex; align-items: center; }
.section-heading { gap: 20px; margin-bottom: 22px; }
.section-heading::after {
  flex: 1;
  height: 1px;
  background: var(--color-border);
  content: '';
}
.section-heading h2 { gap: 10px; font-size: clamp(20px, 2vw, 24px); letter-spacing: .04em; }
.section-heading h2 svg { color: var(--color-accent); }
.section-heading .text-link { order: 1; }
.recent-list {
  display: grid;
  grid-auto-columns: minmax(0, 1fr);
  grid-auto-flow: column;
  padding: 0;
  list-style: none;
}
.recent-list li:not(:last-child) { padding-right: clamp(20px, 3vw, 44px); }
.recent-list li + li {
  padding-left: clamp(20px, 3vw, 44px);
  border-left: 1px solid var(--color-border);
}
.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(16px, 2vw, 26px);
}

@media (max-width: 680px) {
  .home-hero {
    min-height: clamp(340px, 96vw, 405px);
    padding: 26px clamp(16px, 6vw, 32px);
  }
  .hero-image { object-position: 63% 65%; }
  .home-hero::after { background: linear-gradient(0deg, rgb(5 23 19 / 86%), rgb(5 23 19 / 48%) 48%, transparent 85%); }
  .postmark { width: 88px; top: 6%; right: 6%; filter: drop-shadow(0 1px 2px #25352d); }
  .hero-copy h1 { font-size: clamp(38px, 11vw, 52px); }
  .hero-copy p { font-size: clamp(13px, 3.7vw, 16px); margin-top: 8px; letter-spacing: .02em; }
  .hero-actions { gap: 10px; margin-top: 20px; }
  .hero-button { padding-inline: 13px; gap: 6px; }
  .section-heading { gap: 12px; margin-bottom: 16px; }
  .section-heading h2 { gap: 7px; }
  .section-heading .text-link { font-size: 13px; }
  .recent-list, .shortcut-grid { display: block; }
  .recent-list li:not(:last-child), .recent-list li + li { padding: 0; border: none; }
  .recent-list li + li, .shortcut-grid > * + * {
    margin-top: 16px;
    padding-top: 16px;
    border-top: 1px solid var(--color-border);
  }
}
</style>
