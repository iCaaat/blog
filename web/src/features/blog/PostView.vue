<script setup>
import { computed } from 'vue'
import { ArrowLeft, List } from '@lucide/vue'
import { RouterLink, useRoute } from 'vue-router'
import { posts } from './posts'

const route = useRoute()
const post = computed(() => posts.find(({ slug }) => slug === route.params.slug))
</script>

<template>
  <article v-if="post" class="article-page">
    <header class="article-heading">
      <RouterLink class="text-link back-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 文章归档</RouterLink>
      <div class="post-meta">
        <RouterLink :to="{ name: 'posts', query: { category: post.category } }">{{ post.category }}</RouterLink>
        <time :datetime="post.date">{{ post.date.replaceAll('-', '.') }}</time>
      </div>
      <h1>{{ post.title }}</h1>
      <p>{{ post.excerpt }}</p>
    </header>

    <img class="article-cover" :src="post.image" :alt="post.imageAlt" />

    <div class="article-layout">
      <nav class="article-toc" aria-label="文章目录">
        <h2><List :size="17" aria-hidden="true" /> 目录</h2>
        <ol>
          <li v-for="section in post.sections" :key="section.id">
            <RouterLink :to="{ path: route.path, hash: '#' + section.id }" custom v-slot="{ href, navigate }">
              <a :href="href" :aria-current="route.hash === '#' + section.id ? 'location' : undefined" @click="navigate">{{ section.title }}</a>
            </RouterLink>
          </li>
        </ol>
      </nav>

      <div class="article-content">
        <section v-for="section in post.sections" :key="section.id">
          <h2 :id="section.id">{{ section.title }}</h2>
          <p v-for="paragraph in section.paragraphs" :key="paragraph">{{ paragraph }}</p>
          <pre v-if="section.code"><code>{{ section.code }}</code></pre>
        </section>
      </div>
    </div>
  </article>

  <div v-else class="page-heading">
    <h1>文章未找到</h1>
    <RouterLink class="text-link back-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 返回文章归档</RouterLink>
  </div>
</template>

<style scoped>
.post-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; font-size: 12px; }
.post-meta span, .post-meta a { color: var(--color-accent); font-weight: 700; }
.post-meta a:hover { text-decoration: underline; }
.post-meta time { color: var(--color-muted); font-variant-numeric: tabular-nums; }
.article-heading h1 { font-size: clamp(36px, 5vw, 60px); letter-spacing: .035em; text-wrap: balance; }
.article-heading p { margin-top: 11px; color: var(--color-muted); font-size: 16px; }

.article-page { max-width: 1020px; margin: 38px auto 64px; }
.article-heading { margin-bottom: 24px; }
.article-heading .back-link { margin-bottom: 22px; }
.article-heading .post-meta { margin-bottom: 10px; }
.article-cover { height: clamp(180px, 31vw, 340px); border-radius: var(--radius-card); object-fit: cover; background: var(--color-image-placeholder); }
.article-layout {
  display: grid;
  grid-template-columns: minmax(170px, .29fr) minmax(0, 1fr);
  gap: clamp(22px, 4.5vw, 60px);
  margin-top: 34px;
}
.article-toc {
  position: sticky;
  top: 24px;
  align-self: start;
  padding: 14px 16px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.article-toc h2 { display: flex; align-items: center; gap: 6px; font-size: 15px; }
.article-toc ol { padding-left: 20px; margin-top: 8px; font-size: 13px; line-height: 1.85; }
.article-toc a { color: var(--color-muted); }
.article-toc a:hover, .article-toc a[aria-current] { color: var(--color-accent); text-decoration: underline; text-underline-offset: 3px; }
.article-content { min-width: 0; max-width: 44rem; font-size: 16px; line-height: 1.95; }
.article-content section + section { margin-top: 30px; }
.article-content h2 { margin-bottom: 11px; font-size: clamp(23px, 3vw, 28px); }
.article-content p + p { margin-top: 12px; }
.article-content pre {
  overflow-x: auto;
  padding: 16px;
  margin-block: 16px 0;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-code-bg);
  color: var(--color-code-text);
  font: 13px/1.65 var(--font-code);
}
.article-content code { font: inherit; }

html[data-theme='magazine'] .article-heading { padding-bottom: 19px; border-bottom: 1px solid var(--color-border); text-align: center; }
html[data-theme='magazine'] .article-heading .post-meta { justify-content: center; }

@media (max-width: 680px) {
  .article-page { margin-block: 24px 42px; }
  .article-heading .back-link { margin-bottom: 14px; }
  .article-layout { grid-template-columns: 1fr; margin-top: 20px; }
  .article-toc { position: static; }
}
</style>
