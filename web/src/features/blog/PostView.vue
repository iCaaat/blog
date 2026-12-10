<script setup>
import { computed, ref, watch } from 'vue'
import { ArrowLeft, List } from '@lucide/vue'
import { ElAlert, ElSkeleton } from 'element-plus'
import { RouterLink, useRoute } from 'vue-router'
import { fetchPost } from '../../api/posts'
import { apiUrl } from '../../api/http.js'
import { renderMarkdown } from './markdown.js'

const route = useRoute()
const post = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const contentHtml = computed(() => renderMarkdown(post.value?.bodyMarkdown, (id) =>
  apiUrl(`/posts/${encodeURIComponent(post.value.slug)}/images/${id}`),
))

watch(() => route.params.slug, async (slug, _, onCleanup) => {
  if (!slug) return
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  post.value = null
  errorMessage.value = ''
  loading.value = true
  try {
    const article = await fetchPost(slug, controller.signal)
    if (controller.signal.aborted) return
    post.value = article
    document.title = `${article.title} · 山间来信`
  } catch (error) {
    if (controller.signal.aborted) return
    errorMessage.value = error.status === 404 ? '文章未找到' : (error.message || '文章加载失败')
    if (error.status === 404) document.title = '文章未找到 · 山间来信'
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <div v-if="loading" class="article-loading"><ElSkeleton animated :rows="8" /></div>
  <div v-else-if="errorMessage" class="page-heading"><ElAlert type="error" :title="errorMessage" :closable="false" show-icon /><RouterLink class="text-link back-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 返回文章归档</RouterLink></div>
  <article v-else-if="post" class="article-page">
    <header class="article-heading">
      <RouterLink class="text-link back-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 文章归档</RouterLink>
      <div class="post-meta"><RouterLink :to="{ name: 'posts', query: { category: post.category } }">{{ post.category }}</RouterLink><time :datetime="post.publishedAt">{{ post.publishedAt?.slice(0, 10).replaceAll('-', '.') }}</time></div>
      <h1>{{ post.title }}</h1><p>{{ post.excerpt }}</p>
    </header>
    <img v-if="post.coverUrl" class="article-cover" :src="post.coverUrl" :alt="post.coverAlt || ''" />
    <div class="article-layout">
      <nav class="article-toc" aria-label="文章目录"><h2><List :size="17" aria-hidden="true" /> 正文</h2><p>Markdown 文章</p></nav>
      <div class="article-content" v-html="contentHtml" />
    </div>
  </article>
</template>

<style scoped>
.article-loading { max-width: 760px; margin: 60px auto; }
.back-link { display: inline-flex; align-items: center; gap: 5px; margin-bottom: 22px; }
.post-meta { display: flex; gap: 12px; font-size: 12px; }.post-meta a { color: var(--color-accent); font-weight: 700; }.post-meta time { color: var(--color-muted); }
.article-heading h1 { margin-top: 10px; font-size: clamp(36px, 5vw, 60px); letter-spacing: .035em; text-wrap: balance; }.article-heading p { margin-top: 11px; color: var(--color-muted); font-size: 16px; }
.article-cover { height: clamp(180px, 31vw, 340px); border-radius: var(--radius-card); object-fit: cover; background: var(--color-image-placeholder); }.article-layout { display: grid; grid-template-columns: minmax(170px, .29fr) minmax(0, 1fr); gap: clamp(22px, 4.5vw, 60px); margin-top: 34px; }
.article-toc { align-self: start; padding: 14px 16px; border: 1px solid var(--color-border); border-radius: var(--radius-card); background: var(--color-surface); }.article-toc h2 { display: flex; align-items: center; gap: 6px; font-size: 15px; }.article-toc p { margin-top: 6px; color: var(--color-muted); font-size: 13px; }
.article-content { min-width: 0; max-width: 44rem; font-size: 16px; line-height: 1.95; }.article-content :deep(h1), .article-content :deep(h2), .article-content :deep(h3) { margin: 1.5em 0 .45em; line-height: 1.35; }.article-content :deep(p + p) { margin-top: 12px; }.article-content :deep(pre) { overflow-x: auto; padding: 16px; border-radius: 6px; background: var(--color-code-bg); color: var(--color-code-text); font: 13px/1.65 var(--font-code); }.article-content :deep(a) { color: var(--color-accent); text-decoration: underline; }
.article-page { max-width: 1020px; margin: 38px auto 64px; }.page-heading :deep(.el-alert) { margin-bottom: 20px; }
@media (max-width: 680px) { .article-page { margin-block: 24px 42px; }.article-layout { grid-template-columns: 1fr; margin-top: 20px; }.article-toc { order: 2; } }
</style>
