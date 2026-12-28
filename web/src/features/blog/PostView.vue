<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { ArrowLeft, ArrowUp, ChevronDown, List } from '@lucide/vue'
import { ElAlert, ElSkeleton } from 'element-plus'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { fetchPost } from '../../api/posts'
import { apiUrl } from '../../api/http.js'
import { currentBrandName } from '../../composables/useAppearance.js'
import { renderArticle } from './markdown.js'

const route = useRoute()
const router = useRouter()
const post = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const summaryOpen = ref(false)
const longExcerpt = computed(() => (post.value?.excerpt?.length ?? 0) > 180)
const content = computed(() => renderArticle(post.value?.bodyMarkdown, id =>
  apiUrl(`/posts/${encodeURIComponent(post.value.slug)}/images/${id}`),
))
const desktop = window.matchMedia('(min-width: 901px)')
const wide = ref(desktop.matches)
const activeHeading = ref('')
const setWidth = () => { wide.value = desktop.matches }
let frame = 0

function updateActiveHeading() {
  frame = 0
  const headings = content.value.headings
  let active = headings[0]?.id || ''
  for (const heading of headings) {
    const element = document.getElementById(heading.id)
    if (!element || element.getBoundingClientRect().top > 120) break
    active = heading.id
  }
  activeHeading.value = active
}

function trackScroll() {
  if (!frame) frame = requestAnimationFrame(updateActiveHeading)
}

onMounted(() => {
  desktop.addEventListener('change', setWidth)
  window.addEventListener('scroll', trackScroll, { passive: true })
})
onUnmounted(() => {
  desktop.removeEventListener('change', setWidth)
  window.removeEventListener('scroll', trackScroll)
  cancelAnimationFrame(frame)
})

watch(() => route.params.slug, async (slug, _, onCleanup) => {
  if (!slug) return
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  post.value = null
  summaryOpen.value = false
  errorMessage.value = ''
  loading.value = true
  try {
    const article = await fetchPost(slug, controller.signal)
    if (controller.signal.aborted) return
    post.value = article
    document.title = `${article.title} · ${currentBrandName()}`
  } catch (error) {
    if (controller.signal.aborted) return
    errorMessage.value = error.status === 404 ? '文章未找到' : (error.message || '文章加载失败')
    if (error.status === 404) document.title = `文章未找到 · ${currentBrandName()}`
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

watch([loading, () => route.hash], async ([pending, hash]) => {
  if (pending) return
  await nextTick()
  if (hash) document.getElementById(hash.slice(1))?.scrollIntoView({ block: 'start' })
  updateActiveHeading()
}, { flush: 'post' })

function chapterLink(event) {
  const link = event.target.closest('a[href^="#"]')
  if (!link) return
  let hash
  try { hash = decodeURIComponent(link.getAttribute('href').slice(1)) } catch { return }
  const section = content.value.headings.find(heading => heading.id === hash || heading.id === `section-${hash}`)
  if (section) {
    event.preventDefault()
    router.push({ hash: `#${section.id}` })
  }
}

function scrollToTop() {
  if (route.hash) router.replace({ hash: '' })
  window.scrollTo({ top: 0, behavior: 'instant' })
}
</script>

<template>
  <div v-if="loading" class="article-loading"><ElSkeleton animated :rows="8" /></div>
  <div v-else-if="errorMessage" class="page-heading">
    <ElAlert type="error" :title="errorMessage" :closable="false" show-icon />
    <RouterLink class="text-link back-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 返回文章归档</RouterLink>
  </div>
  <article v-else-if="post" class="article-page" :class="{ 'without-toc': !content.headings.length }">
    <RouterLink class="text-link back-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 文章归档</RouterLink>
    <header class="article-heading">
      <div class="post-meta">
        <RouterLink :to="{ name: 'posts', query: { category: post.category } }">{{ post.category }}</RouterLink>
        <span aria-hidden="true">·</span>
        <time :datetime="post.publishedAt">{{ post.publishedAt?.slice(0, 10).replaceAll('-', '.') }}</time>
      </div>
      <h1>{{ post.title }}</h1>
      <p v-if="post.excerpt" id="article-excerpt" :class="{ 'is-long': longExcerpt && !summaryOpen }">{{ post.excerpt }}</p>
      <button v-if="longExcerpt" class="excerpt-toggle text-link" type="button"
        aria-controls="article-excerpt" :aria-expanded="summaryOpen" @click="summaryOpen = !summaryOpen">
        {{ summaryOpen ? '收起摘要' : '展开摘要' }} <ChevronDown :size="14" aria-hidden="true" />
      </button>
      <img v-if="post.coverUrl" class="article-cover" :src="post.coverUrl" :alt="post.coverAlt || ''" />
    </header>
    <div class="article-layout">
      <details v-if="content.headings.length" class="article-toc" :open="wide">
        <summary><List :size="17" aria-hidden="true" /> 文章目录 <ChevronDown class="toc-arrow" :size="16" /></summary>
        <nav aria-label="文章目录">
          <RouterLink
            v-for="heading in content.headings" :key="heading.id"
            :to="{ hash: '#' + heading.id }"
            :class="{ active: activeHeading === heading.id }"
            :aria-current="activeHeading === heading.id ? 'location' : undefined"
            :style="{ '--indent': Math.min(3, Math.max(0, heading.level - 2)) }"
          >{{ heading.title }}</RouterLink>
        </nav>
      </details>
      <div class="article-content" v-html="content.html" @click="chapterLink" />
    </div>
    <footer class="article-end">
      <RouterLink class="text-link" :to="{ name: 'posts' }"><ArrowLeft :size="16" /> 返回文章归档</RouterLink>
      <button type="button" class="text-link" @click="scrollToTop">回到顶部 <ArrowUp :size="16" /></button>
    </footer>
  </article>
</template>

<style scoped>
.article-loading { max-width: 760px; margin: 60px auto; }
.page-heading :deep(.el-alert) { margin-bottom: 20px; }
.article-page { max-width: 1080px; margin: 42px auto 72px; --reading-width: 780px; }
.article-page.without-toc { max-width: var(--reading-width); }
.back-link { margin-bottom: 32px; }
.article-heading { max-width: var(--reading-width); padding-bottom: 28px; border-bottom: 1px solid var(--color-border); }
.post-meta { display: flex; align-items: center; gap: 10px; color: var(--color-muted); font-size: 13px; }
.post-meta a { color: var(--color-accent); font-weight: 700; }
.post-meta a:hover { text-decoration: underline; text-underline-offset: 4px; }
.article-heading h1 {
  margin-top: 14px;
  font-size: clamp(28px, 3vw, 43px);
  line-height: 1.32;
  letter-spacing: .01em;
  overflow-wrap: anywhere;
  text-wrap: balance;
}
.article-heading p {
  margin-top: 20px;
  color: var(--color-muted);
  font-size: 15px;
  line-height: 1.85;
  overflow-wrap: anywhere;
}
.excerpt-toggle { display: none; }
.article-cover { margin-top: 24px; max-height: 360px; border-radius: 9px; object-fit: cover; background: var(--color-image-placeholder); }
.article-layout {
  display: grid;
  grid-template-columns: minmax(0, var(--reading-width)) minmax(165px, 1fr);
  column-gap: clamp(32px, 5vw, 65px);
  align-items: start;
  margin-top: 30px;
}
.without-toc .article-layout { grid-template-columns: minmax(0, 1fr); }

.article-toc { grid-column: 2; grid-row: 1; position: sticky; top: 28px; min-width: 0; }
.article-toc summary {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  list-style: none;
}
.article-toc summary::-webkit-details-marker { display: none; }
.toc-arrow { margin-left: auto; rotate: -90deg; transition: rotate .15s; }
.article-toc[open] .toc-arrow { rotate: 0deg; }
.article-toc nav {
  border-left: 1px solid var(--color-border);
  margin-top: 8px;
  max-height: calc(100vh - 104px);
  overflow-y: auto;
  scrollbar-width: thin;
}
.article-toc nav a {
  display: block;
  font-size: 13px;
  line-height: 1.5;
  padding: 8px 8px 8px calc(12px + 12px * var(--indent));
  color: var(--color-muted);
  border-left: 2px solid transparent;
  margin-left: -1px;
  overflow-wrap: anywhere;
}
.article-toc nav a:hover { color: var(--color-accent); background: var(--color-accent-soft); }
.article-toc nav a.active { color: var(--color-accent); font-weight: 700; border-left-color: var(--color-accent); background: var(--color-accent-soft); }

.article-content {
  grid-column: 1;
  grid-row: 1;
  min-width: 0;
  font-size: 16px;
  line-height: 1.9;
  overflow-wrap: anywhere;
}
.article-content :deep(h1), .article-content :deep(h2), .article-content :deep(h3),
.article-content :deep(h4), .article-content :deep(h5), .article-content :deep(h6) {
  margin: 1.65em 0 .65em;
  line-height: 1.4;
  font-weight: 700;
  scroll-margin-top: 28px;
}
.article-content :deep(h1), .article-content :deep(h2) { padding-bottom: .45em; border-bottom: 1px solid var(--color-border); font-size: 25px; }
.article-content :deep(h3) { font-size: 20px; }
.article-content :deep(h4), .article-content :deep(h5), .article-content :deep(h6) { font-size: 17px; }
.article-content :deep(> :first-child) { margin-top: 0; }
.article-content :deep(p), .article-content :deep(ul), .article-content :deep(ol),
.article-content :deep(pre), .article-content :deep(blockquote), .article-content :deep(.article-table) { margin-block: 14px; }
.article-content :deep(ul), .article-content :deep(ol) { padding-left: 1.65em; }
.article-content :deep(li + li) { margin-top: .4em; }
.article-content :deep(li > p) { margin-block: .4em; }
.article-content :deep(a) { color: var(--color-accent); text-decoration: underline; text-underline-offset: .2em; }
.article-content :deep(code) { font: .9em/1.5 var(--font-code); background: var(--color-code-bg); color: var(--color-code-text); padding: .14em .35em; border-radius: 4px; }
.article-content :deep(pre) { overflow-x: auto; border: 1px solid var(--color-border); padding: 16px 18px; border-radius: 8px; background: var(--color-code-bg); color: var(--color-code-text); font: 13px/1.75 var(--font-code); tab-size: 4; }
.article-content :deep(pre code) { font: inherit; background: transparent; padding: 0; color: inherit; }
.article-content :deep(blockquote) { margin-inline: 0; padding: 9px 18px; border-left: 3px solid var(--color-accent); background: var(--color-accent-soft); color: var(--color-muted); border-radius: 0 6px 6px 0; }
.article-content :deep(blockquote > :first-child) { margin-top: 0; }
.article-content :deep(blockquote > :last-child) { margin-bottom: 0; }
.article-content :deep(.article-table) { max-width: 100%; overflow-x: auto; border: 1px solid var(--color-border); border-radius: 8px; }
.article-content :deep(table) { border-collapse: collapse; width: 100%; min-width: 440px; font-size: 14px; line-height: 1.7; text-align: left; }
.article-content :deep(th) { background: var(--color-accent-soft); color: var(--color-accent); font-weight: 700; }
.article-content :deep(th), .article-content :deep(td) { padding: 12px 14px; vertical-align: top; text-align: left; border-right: 1px solid var(--color-border); border-bottom: 1px solid var(--color-border); }
.article-content :deep(th:last-child), .article-content :deep(td:last-child) { border-right: 0; }
.article-content :deep(tbody tr:last-child td) { border-bottom: 0; }
.article-content :deep(tbody tr:nth-child(even)) { background: var(--color-surface); }
.article-content :deep(img) { width: auto; max-width: 100%; max-height: 680px; object-fit: contain; margin: 18px auto; border-radius: 6px; }
.article-content :deep(hr) { margin: 30px 0; border: 0; border-top: 1px solid var(--color-border); }
.article-end { display: flex; align-items: center; justify-content: space-between; gap: 10px; max-width: var(--reading-width); border-top: 1px solid var(--color-border); margin-top: 42px; padding-top: 18px; }
.article-end button { border: 0; background: transparent; cursor: pointer; padding: 6px 0; }

@media (max-width: 900px) {
  .article-page { max-width: var(--reading-width); }
  .article-layout { grid-template-columns: minmax(0, 1fr); margin-top: 22px; row-gap: 24px; }
  .article-content { grid-column: 1; grid-row: auto; }
  .article-toc { grid-column: 1; grid-row: auto; position: static; border: 1px solid var(--color-border); background: var(--color-surface); border-radius: 8px; padding: 8px 14px; }
  .article-toc nav { max-height: 280px; margin-bottom: 10px; }
  .article-toc summary { min-height: 38px; }
}
@media (max-width: 680px) {
  .article-page { margin-block: 24px 44px; }
  .back-link { margin-bottom: 24px; }
  .article-heading { padding-bottom: 22px; }
  .article-heading h1 { font-size: 28px; }
  .article-heading p { margin-top: 16px; font-size: 14px; }
  .article-heading p.is-long { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 4; overflow: hidden; }
  .excerpt-toggle { display: inline-flex; align-items: center; min-height: 34px; border: 0; padding: 2px 0; background: transparent; cursor: pointer; }
  .excerpt-toggle[aria-expanded="true"] svg { rotate: 180deg; }
  .article-content { font-size: 15px; line-height: 1.85; }
  .article-content :deep(h1), .article-content :deep(h2) { font-size: 22px; }
  .article-content :deep(h3) { font-size: 19px; }
  .article-content :deep(th), .article-content :deep(td) { padding: 10px; }
  .article-content :deep(th:first-child), .article-content :deep(td:first-child) { min-width: 110px; }
}
</style>
