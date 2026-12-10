<script setup>
import { computed, ref, watch } from 'vue'
import { ArrowUpRight, CircleCheck, FileText, Plus, SquarePen } from '@lucide/vue'
import { ElButton, ElTag } from 'element-plus'
import 'element-plus/es/components/tag/style/css'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { listAdminPosts } from './adminPostsApi.js'

const route = useRoute()
const router = useRouter()
const result = ref(null)
const loading = ref(true)
const error = ref('')
const attempt = ref(0)
const state = computed(() => ['draft', 'published'].includes(route.query.status) ? route.query.status : '')
const category = computed(() => typeof route.query.category === 'string' ? route.query.category : '')
const page = computed(() => {
  const value = Number(route.query.page)
  return Number.isInteger(value) && value > 0 && value <= 2147483647 ? value : 1
})
const counts = computed(() => {
  const totals = result.value?.counts
  return [
    { label: '全部文章', value: totals ? totals.draft + totals.published : '—', icon: FileText },
    { label: '草稿', value: totals?.draft ?? '—', icon: SquarePen },
    { label: '已发布', value: totals?.published ?? '—', icon: CircleCheck },
  ]
})

function filter(status = state.value, topic = category.value, number = 1) {
  router.push({ name: 'admin-posts', query: {
    status: status || undefined, category: topic || undefined, page: number > 1 ? number : undefined,
  } })
}

watch([page, state, category, attempt], async ([number, status, topic], _, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  error.value = ''
  try {
    const data = await listAdminPosts({ page: number, status, category: topic, signal: controller.signal })
    if (controller.signal.aborted) return
    result.value = data
  } catch (failure) {
    if (controller.signal.aborted) return
    if (failure.status === 401) {
      router.replace({ name: 'admin-login', query: { redirect: route.fullPath } })
      return
    }
    error.value = failure.message || '文章加载失败'
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <header class="overview-heading">
    <div>
      <h1>文章管理</h1>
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
    <div class="filters">
      <label>状态
        <select :value="state" @change="filter($event.target.value)">
          <option value="">全部状态</option>
          <option value="draft">草稿</option>
          <option value="published">已发布</option>
        </select>
      </label>
      <label>分类
        <select :value="category" @change="filter(state, $event.target.value)">
          <option value="">全部分类</option>
          <option v-if="category && !result?.categories.includes(category)" :value="category">{{ category }}</option>
          <option v-for="topic in result?.categories" :key="topic" :value="topic">{{ topic }}</option>
        </select>
      </label>
    </div>
    <div v-if="loading" class="list-state" role="status">正在加载文章…</div>
    <div v-else-if="error" class="list-state">
      <p role="alert">{{ error }}</p>
      <ElButton @click="attempt++">重试</ElButton>
    </div>
    <p v-else-if="!result?.records.length" class="list-state">没有符合条件的文章。</p>
    <ul v-else>
      <li v-for="post in result.records" :key="post.id">
        <RouterLink class="article-row" :to="{ name: 'admin-editor', params: { id: post.id } }">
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
          <time :datetime="post.updatedAt">{{ post.updatedAt?.slice(0, 10).replaceAll('-', '.') }}</time>
          <ArrowUpRight :size="16" aria-hidden="true" />
        </RouterLink>
      </li>
    </ul>
    <nav v-if="!loading && !error && (result?.pages > 1 || page > 1)" class="pagination" aria-label="文章分页">
      <ElButton :disabled="page <= 1" @click="filter(state, category, page - 1)">上一页</ElButton>
      <span>第 {{ page }} 页</span>
      <ElButton :disabled="page >= result.pages" @click="filter(state, category, page + 1)">下一页</ElButton>
    </nav>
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
.filters, .pagination { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; padding: 12px 20px; }
.filters { border-bottom: 1px solid var(--color-border); }
.filters label { display: flex; align-items: center; gap: 6px; font-size: 13px; }
.filters select {
  max-width: 150px;
  min-height: 34px;
  padding: 4px 8px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
}
.list-state { padding: 20px; color: var(--color-muted); }
.list-state p { margin-bottom: 10px; }
.pagination { justify-content: center; }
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
