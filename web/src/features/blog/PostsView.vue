<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElAlert, ElButton, ElSkeleton } from 'element-plus'
import PostRow from './components/PostRow.vue'
import { fetchPostCategories, fetchPosts } from '../../api/posts'

const route = useRoute()
const router = useRouter()
const result = ref({ records: [], page: 1, pageSize: 10, total: 0, pages: 0 })
const loading = ref(true)
const errorMessage = ref('')
const category = computed(() => typeof route.query.category === 'string' ? route.query.category : '')
const categories = ref([])
const currentPage = computed(() => {
  const page = Number(route.query.page)
  return Number.isSafeInteger(page) && page > 0 ? page : 1
})
const retry = ref(0)
const groups = computed(() => {
  const byYear = new Map()
  for (const post of result.value.records) {
    const year = (post.publishedAt ?? '').slice(0, 4) || '未分类'
    if (!byYear.has(year)) byYear.set(year, [])
    byYear.get(year).push(post)
  }
  return byYear
})

watch([category, currentPage, retry], async ([topic, page], _, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  errorMessage.value = ''
  try {
    const response = await fetchPosts({ page, category: topic, signal: controller.signal })
    if (!controller.signal.aborted) result.value = response
  } catch (error) {
    if (!controller.signal.aborted) errorMessage.value = error.message || '文章加载失败'
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

function goToPage(page) {
  router.push({ name: 'posts', query: { ...(category.value ? { category: category.value } : {}), ...(page > 1 ? { page } : {}) } })
}

const categoryRequest = new AbortController()
onMounted(async () => {
  try { categories.value = await fetchPostCategories(categoryRequest.signal) }
  catch { /* The archive remains readable when categories are unavailable. */ }
})
onUnmounted(() => categoryRequest.abort())
</script>

<template>
  <header class="page-heading">
    <h1>文章归档</h1>
    <p>按年份翻阅，或从一个主题开始。</p>
  </header>

  <nav class="category-filter" aria-label="文章分类">
    <RouterLink :to="{ name: 'posts' }" :class="{ selected: !category }" :aria-current="!category ? 'page' : undefined">全部</RouterLink>
    <RouterLink v-for="label in categories" :key="label" :to="{ name: 'posts', query: { category: label } }" :class="{ selected: label === category }" :aria-current="label === category ? 'page' : undefined">{{ label }}</RouterLink>
  </nav>

  <div v-if="errorMessage" class="load-error">
    <ElAlert type="error" :title="errorMessage" :closable="false" show-icon />
    <ElButton @click="retry++">重试</ElButton>
  </div>
  <div v-else-if="loading" class="loading-list"><ElSkeleton v-for="item in 3" :key="item" animated :rows="2" /></div>
  <p v-else-if="!result.records.length" class="empty-state">还没有符合条件的已发布文章。</p>
  <template v-else>
    <section v-for="[year, entries] in groups" :key="year" class="archive-group" :aria-labelledby="`year-${year}`">
      <h2 :id="`year-${year}`">{{ year }}</h2>
      <ul class="post-list"><PostRow v-for="post in entries" :key="post.slug" :post="post" /></ul>
    </section>
  </template>
    <nav v-if="!loading && !errorMessage && (result.pages > 1 || currentPage > 1)" class="pagination" aria-label="文章分页">
      <ElButton :disabled="result.page <= 1" @click="goToPage(result.page - 1)">上一页</ElButton>
      <span>第 {{ result.page }} 页</span>
      <ElButton :disabled="result.page >= result.pages" @click="goToPage(result.page + 1)">下一页</ElButton>
    </nav>
</template>

<style scoped>
.category-filter { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 36px; }
.category-filter a { padding: 5px 13px; border: 1px solid var(--color-border); border-radius: 5px; color: var(--color-muted); background: var(--color-surface); font-size: 13px; font-weight: 600; }
.category-filter a:hover { border-color: var(--color-accent); color: var(--color-accent); }
.category-filter .selected, .category-filter .selected:hover { border-color: var(--color-accent); color: var(--color-on-accent); background: var(--color-accent); }
.archive-group { display: grid; grid-template-columns: 120px minmax(0, 1fr); gap: 22px; margin-bottom: 36px; }
.archive-group h2 { padding-top: 12px; font-size: 25px; color: var(--color-accent); }
.loading-list { display: grid; gap: 20px; }
.load-error { display: grid; justify-items: start; gap: 10px; }
.empty-state { padding: 40px 0; color: var(--color-muted); }
.pagination { display: flex; align-items: center; justify-content: center; gap: 16px; margin: 24px 0 60px; color: var(--color-muted); font-size: 13px; }
@media (max-width: 680px) { .category-filter { margin-bottom: 24px; } .archive-group { grid-template-columns: 1fr; gap: 10px; margin-bottom: 26px; } .archive-group h2 { padding-top: 0; } .pagination { gap: 8px; } }
</style>
