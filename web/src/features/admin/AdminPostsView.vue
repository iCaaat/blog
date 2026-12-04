<script setup>
import { ArrowUpRight, CircleCheck, FileText, Plus, SquarePen } from '@lucide/vue'
import { ElTag } from 'element-plus'
import 'element-plus/es/components/tag/style/css'
import { RouterLink } from 'vue-router'
import { sampleArticles } from './sampleArticles'

const publishedCount = sampleArticles.filter(({ status }) => status === 'published').length
const counts = [
  { label: '全部文章', value: sampleArticles.length, icon: FileText },
  { label: '草稿', value: sampleArticles.length - publishedCount, icon: SquarePen },
  { label: '已发布', value: publishedCount, icon: CircleCheck },
]
</script>

<template>
  <header class="overview-heading">
    <div>
      <h1>文章管理</h1>
      <p>界面预览 · 示例文章</p>
    </div>
    <RouterLink class="new-article" :to="{ name: 'admin-editor' }">
      <Plus :size="17" aria-hidden="true" /> 新建文章
    </RouterLink>
  </header>

  <dl class="article-counts">
    <div v-for="item in counts" :key="item.label">
      <dt><component :is="item.icon" :size="17" aria-hidden="true" />{{ item.label }}</dt>
      <dd>{{ item.value }}</dd>
    </div>
  </dl>

  <section class="article-list" aria-labelledby="article-list-heading">
    <h2 id="article-list-heading">文章列表</h2>
    <ul>
      <li v-for="post in sampleArticles" :key="post.slug">
        <RouterLink class="article-row" :to="{ name: 'admin-editor', params: { slug: post.slug } }">
          <span class="article-title">
            <strong>{{ post.title }}</strong>
            <span>{{ post.category }}</span>
          </span>
          <ElTag
            class="article-status"
            :class="{ 'is-published': post.status === 'published' }"
            size="small"
            round
            disable-transitions
          >
            {{ post.status === 'published' ? '已发布' : '草稿' }}
          </ElTag>
          <time :datetime="post.date">{{ post.date.replaceAll('-', '.') }}</time>
          <ArrowUpRight :size="16" aria-hidden="true" />
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.overview-heading {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 25px;
}
h1 { font-size: clamp(31px, 4vw, 44px); }
.overview-heading p { margin-top: 7px; color: var(--color-muted); font-size: 14px; }
.new-article {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  border-radius: 6px;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 14px;
  font-weight: 700;
}
.new-article:hover { filter: brightness(1.12); }
.article-counts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin: 0 0 23px;
}
.article-counts > div, .article-list {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.article-counts > div { padding: 15px 18px; }
.article-counts dt { display: flex; align-items: center; gap: 7px; color: var(--color-muted); font-size: 14px; }
.article-counts dt svg { color: var(--color-accent); }
.article-counts dd { margin: 3px 0 0; font-size: 28px; line-height: 1.35; font-weight: 750; }
.article-list h2 { padding: 17px 20px; border-bottom: 1px solid var(--color-border); font-size: 19px; }
.article-list ul { list-style: none; padding: 0; }
.article-list li + li { border-top: 1px solid var(--color-border); }
.article-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 74px 94px auto;
  align-items: center;
  justify-items: start;
  gap: 14px;
  padding: 15px 20px;
}
.article-row:hover { background: var(--color-accent-soft); }
.article-row:focus-visible { outline-offset: -3px; }
.article-title { display: grid; min-width: 0; gap: 2px; }
.article-title strong { overflow-wrap: anywhere; }
.article-title span, time { color: var(--color-muted); font-size: 13px; }
.article-status.el-tag {
  --el-tag-bg-color: var(--color-bg);
  --el-tag-border-color: var(--color-border);
  --el-tag-text-color: var(--color-muted);
}
.article-status.is-published {
  --el-tag-bg-color: var(--color-accent-soft);
  --el-tag-border-color: var(--color-accent-soft);
  --el-tag-text-color: var(--color-accent);
}
time { font-variant-numeric: tabular-nums; }
.article-row svg { color: var(--color-accent); }

@media (max-width: 560px) {
  .article-counts { gap: 7px; }
  .article-counts > div { padding: 10px 8px; }
  .article-counts dt { gap: 4px; font-size: 12px; }
  .article-counts dt svg { width: 13px; }
  .article-counts dd { font-size: 24px; }
  .article-list h2 { padding: 13px; }
  .article-row { grid-template-columns: minmax(0, 1fr) auto auto; gap: 4px 9px; padding: 12px; }
  .article-row time { grid-row: 2; }
  .article-row svg { grid-area: 1 / 3; }
}
</style>
