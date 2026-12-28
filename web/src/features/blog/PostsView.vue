<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ArrowLeft, ArrowRight, ArrowUpRight, FileText, LayoutGrid, List, RotateCw, Search, X } from '@lucide/vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { fetchPostCategories, fetchPosts } from '../../api/posts'
import { handleSpotlightMove } from '../../composables/useSpotlight'

const route = useRoute()
const router = useRouter()

const result = ref({ records: [], page: 1, pageSize: 10, total: 0, pages: 0 })
const loading = ref(true)
const errorMessage = ref('')
const categories = ref([])
const retry = ref(0)

// Interactive view mode & instant filter
const viewMode = ref('stream') // 'stream' | 'grid'
const searchOpen = ref(false)
const searchQuery = ref('')
const searchInputRef = ref(null)
const hoveredSlug = ref(null)

const category = computed(() => (typeof route.query.category === 'string' ? route.query.category : ''))
const currentPage = computed(() => {
  const page = Number(route.query.page)
  return Number.isSafeInteger(page) && page > 0 ? page : 1
})

const filteredRecords = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return result.value.records
  return result.value.records.filter((post) =>
    (post.title ?? '').toLowerCase().includes(q) ||
    (post.excerpt ?? '').toLowerCase().includes(q) ||
    (post.category ?? '').toLowerCase().includes(q),
  )
})

const yearGroups = computed(() => {
  const byYear = new Map()
  for (const post of filteredRecords.value) {
    const year = (post.publishedAt ?? post.date ?? '').slice(0, 4) || '—'
    if (!byYear.has(year)) byYear.set(year, [])
    byYear.get(year).push(post)
  }
  return byYear
})

watch(
  [category, currentPage, retry],
  async ([topic, page], _, onCleanup) => {
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    loading.value = true
    errorMessage.value = ''
    try {
      const response = await fetchPosts({ page, category: topic, signal: controller.signal })
      if (!controller.signal.aborted) result.value = response
    } catch (error) {
      if (!controller.signal.aborted) errorMessage.value = error.message || '加载失败'
    } finally {
      if (!controller.signal.aborted) loading.value = false
    }
  },
  { immediate: true },
)

function goToPage(page) {
  router.push({
    name: 'posts',
    query: {
      ...(category.value ? { category: category.value } : {}),
      ...(page > 1 ? { page } : {}),
    },
  })
}

async function openSearch() {
  searchOpen.value = true
  await nextTick()
  searchInputRef.value?.focus()
}

function closeSearch() {
  searchQuery.value = ''
  searchOpen.value = false
}

function onGlobalKey(event) {
  if (event.key === '/' && !searchOpen.value && !['INPUT', 'TEXTAREA'].includes(document.activeElement?.tagName)) {
    event.preventDefault()
    openSearch()
  } else if (event.key === 'Escape' && searchOpen.value) {
    closeSearch()
  }
}

function formatMonthDay(post) {
  return (post.publishedAt ?? post.date ?? '').slice(5, 10).replace('-', '.')
}

function cardPatternStyle(slug = '') {
  let hash = 0
  for (let i = 0; i < slug.length; i += 1) {
    hash = ((hash << 5) - hash) + slug.charCodeAt(i)
  }
  const x1 = 20 + (Math.abs(hash) % 60)
  const y1 = 20 + (Math.abs(hash >> 3) % 55)
  return {
    backgroundImage: `radial-gradient(circle at ${x1}% ${y1}%, color-mix(in srgb, var(--color-accent) 26%, transparent), transparent 62%), radial-gradient(circle at ${100 - x1}% ${100 - y1}%, color-mix(in srgb, var(--accent-secondary) 20%, transparent), transparent 64%)`,
  }
}

const categoryRequest = new AbortController()
onMounted(async () => {
  window.addEventListener('keydown', onGlobalKey)
  try {
    categories.value = await fetchPostCategories(categoryRequest.signal)
  } catch {
    // Archive still works without category metadata
  }
})

onBeforeUnmount(() => {
  categoryRequest.abort()
  window.removeEventListener('keydown', onGlobalKey)
})
</script>

<template>
  <div class="modern-posts" @pointermove="handleSpotlightMove">
    <!-- 1. Unified Interactive Control Bar -->
    <div class="posts-toolbar">
      <nav class="topic-rail" aria-label="文章分类">
        <RouterLink
          :to="{ name: 'posts' }"
          class="topic-pill"
          :class="{ 'is-selected': !category }"
          :aria-current="!category ? 'page' : undefined"
        >
          全部
        </RouterLink>
        <RouterLink
          v-for="label in categories"
          :key="label"
          :to="{ name: 'posts', query: { category: label } }"
          class="topic-pill"
          :class="{ 'is-selected': label === category }"
          :aria-current="label === category ? 'page' : undefined"
        >
          {{ label }}
        </RouterLink>
      </nav>

      <div class="toolbar-controls">
        <div class="search-capsule" :class="{ 'is-expanded': searchOpen || searchQuery }">
          <button
            v-if="!searchOpen && !searchQuery"
            type="button"
            class="icon-tool-btn"
            aria-label="筛选文章 (快捷键 /)"
            title="筛选 (/)"
            @click="openSearch"
          >
            <Search :size="15" aria-hidden="true" />
          </button>
          <template v-else>
            <Search :size="14" class="search-lead-icon" aria-hidden="true" />
            <input
              ref="searchInputRef"
              v-model="searchQuery"
              type="search"
              class="search-input"
              placeholder="筛选..."
              aria-label="筛选当前页文章"
            />
            <button type="button" class="search-clear-btn" aria-label="清除筛选" @click="closeSearch">
              <X :size="13" aria-hidden="true" />
            </button>
          </template>
        </div>

        <div class="view-toggle" role="radiogroup" aria-label="视图模式">
          <button
            type="button"
            role="radio"
            :aria-checked="viewMode === 'stream'"
            class="view-btn"
            :class="{ 'is-active': viewMode === 'stream' }"
            aria-label="列表视图"
            @click="viewMode = 'stream'"
          >
            <List :size="15" aria-hidden="true" />
          </button>
          <button
            type="button"
            role="radio"
            :aria-checked="viewMode === 'grid'"
            class="view-btn"
            :class="{ 'is-active': viewMode === 'grid' }"
            aria-label="卡片视图"
            @click="viewMode = 'grid'"
          >
            <LayoutGrid :size="15" aria-hidden="true" />
          </button>
        </div>
      </div>
    </div>

    <!-- 2. States -->
    <div v-if="errorMessage" class="state-box">
      <p class="state-label">{{ errorMessage }}</p>
      <button type="button" class="retry-pill" @click="retry++">
        <RotateCw :size="14" aria-hidden="true" />
        <span>重试</span>
      </button>
    </div>

    <div v-else-if="loading" class="skeleton-stack" aria-hidden="true">
      <div v-for="n in 4" :key="n" class="skeleton-card" />
    </div>

    <div v-else-if="!filteredRecords.length" class="state-box">
      <span class="empty-orb" aria-hidden="true">
        <FileText :size="22" :stroke-width="1.6" />
      </span>
      <p class="state-label">{{ searchQuery ? '无匹配条目' : '暂无已发布文章' }}</p>
    </div>

    <!-- 3A. Stream View -->
    <div
      v-else-if="viewMode === 'stream'"
      class="chronicle-stream"
      :class="{ 'has-hover': Boolean(hoveredSlug) }"
      @mouseleave="hoveredSlug = null"
    >
      <section
        v-for="[year, entries] in yearGroups"
        :key="year"
        class="year-section"
        :aria-labelledby="`year-${year}`"
      >
        <div class="year-rail">
          <h2 :id="`year-${year}`" class="year-pill">{{ year }}</h2>
        </div>

        <ul class="stream-list">
          <li
            v-for="post in entries"
            :key="post.slug"
            @mouseenter="hoveredSlug = post.slug"
          >
            <RouterLink
              :to="{ name: 'post', params: { slug: post.slug } }"
              class="aurora-card stream-card"
              :class="{
                'is-focused': hoveredSlug === post.slug,
                'is-receded': hoveredSlug && hoveredSlug !== post.slug,
              }"
            >
              <span class="stream-accent-bar" aria-hidden="true" />
              <time class="stream-date" :datetime="post.publishedAt ?? post.date">
                {{ formatMonthDay(post) }}
              </time>
              <div class="stream-body">
                <h3 class="stream-title">{{ post.title }}</h3>
                <p v-if="post.excerpt" class="stream-excerpt">{{ post.excerpt }}</p>
              </div>
              <span v-if="post.readingMinutes" class="stream-read">{{ post.readingMinutes }} 分钟</span>
              <span v-if="post.category" class="stream-tag">{{ post.category }}</span>
              <ArrowUpRight :size="17" class="stream-arrow" aria-hidden="true" />
            </RouterLink>
          </li>
        </ul>
      </section>
    </div>

    <!-- 3B. Gallery Grid View -->
    <div v-else class="gallery-grid">
      <RouterLink
        v-for="post in filteredRecords"
        :key="post.slug"
        :to="{ name: 'post', params: { slug: post.slug } }"
        class="aurora-card gallery-card"
      >
        <div class="gallery-visual" :style="!post.coverUrl ? cardPatternStyle(post.slug) : undefined">
          <img v-if="post.coverUrl" :src="post.coverUrl" :alt="post.coverAlt || ''" loading="lazy" />
          <span v-if="post.category" class="gallery-tag">{{ post.category }}</span>
        </div>
        <div class="gallery-copy">
          <div class="gallery-meta">
            <time :datetime="post.publishedAt ?? post.date">
              {{ (post.publishedAt ?? post.date ?? '').slice(0, 10).replaceAll('-', '.') }}
              <template v-if="post.readingMinutes"> · {{ post.readingMinutes }} 分钟</template>
            </time>
            <ArrowUpRight :size="15" class="gallery-arrow" aria-hidden="true" />
          </div>
          <h3 class="gallery-title">{{ post.title }}</h3>
          <p v-if="post.excerpt" class="gallery-excerpt">{{ post.excerpt }}</p>
        </div>
      </RouterLink>
    </div>

    <!-- 4. Pagination -->
    <nav
      v-if="!loading && !errorMessage && (result.pages > 1 || currentPage > 1)"
      class="capsule-pagination"
      aria-label="文章分页"
    >
      <button
        type="button"
        class="page-btn"
        :disabled="result.page <= 1"
        aria-label="上一页"
        @click="goToPage(result.page - 1)"
      >
        <ArrowLeft :size="15" aria-hidden="true" />
      </button>
      <span class="page-indicator">{{ result.page }} / {{ Math.max(result.pages, result.page) }}</span>
      <button
        type="button"
        class="page-btn"
        :disabled="result.page >= result.pages"
        aria-label="下一页"
        @click="goToPage(result.page + 1)"
      >
        <ArrowRight :size="15" aria-hidden="true" />
      </button>
    </nav>
  </div>
</template>

<style scoped>
.modern-posts {
  padding-block: 12px 56px;
}

.posts-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 26px;
}

.topic-rail {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
}

.topic-pill {
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: color-mix(in srgb, var(--color-surface) 80%, transparent);
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 650;
  transition: background-color 0.2s ease, color 0.2s ease, border-color 0.2s ease;
}

.topic-pill:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.topic-pill.is-selected {
  border-color: transparent;
  background: var(--pill-highlight-bg);
  color: var(--pill-highlight-text);
  box-shadow: var(--pill-highlight-glow);
}

.toolbar-controls {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.search-capsule {
  display: inline-flex;
  align-items: center;
  height: 34px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  transition: width 0.28s cubic-bezier(0.22, 1, 0.36, 1), border-color 0.2s ease;
}

.search-capsule.is-expanded {
  padding-inline: 11px 6px;
  gap: 6px;
  border-color: var(--color-accent);
}

.icon-tool-btn {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  transition: color 0.2s ease;
}

.icon-tool-btn:hover {
  color: var(--color-accent);
}

.search-lead-icon {
  color: var(--color-accent);
  flex-shrink: 0;
}

.search-input {
  width: 136px;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: var(--color-text);
}

.search-input::-webkit-search-cancel-button {
  display: none;
}

.search-clear-btn {
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: none;
  border-radius: 50%;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  cursor: pointer;
}

.view-toggle {
  display: inline-flex;
  padding: 3px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
}

.view-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  transition: background-color 0.2s ease, color 0.2s ease;
}

.view-btn.is-active {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.skeleton-stack {
  display: grid;
  gap: 12px;
}

.skeleton-card {
  height: 78px;
  border-radius: 16px;
  background: linear-gradient(
    90deg,
    var(--color-surface) 25%,
    color-mix(in srgb, var(--color-accent-soft) 55%, var(--color-surface)) 50%,
    var(--color-surface) 75%
  );
  background-size: 200% 100%;
  border: 1px solid var(--color-border);
  animation: pulse-shimmer 1.6s ease-in-out infinite;
}

@keyframes pulse-shimmer {
  0% { background-position: 100% 0; }
  100% { background-position: -100% 0; }
}

.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  min-height: 220px;
  border-radius: var(--bento-radius);
  border: 1px dashed var(--color-border);
  color: var(--color-muted);
}

.empty-orb {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: 15px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.state-label {
  font-size: 13.5px;
  font-weight: 600;
}

.retry-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 15px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.retry-pill:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.chronicle-stream {
  display: grid;
  gap: 28px;
}

.year-section {
  display: grid;
  grid-template-columns: 82px minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}

.year-rail {
  position: sticky;
  top: 84px;
  padding-top: 10px;
}

.year-pill {
  display: inline-flex;
  padding: 4px 11px;
  border-radius: 999px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 13px;
  font-weight: 750;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.04em;
}

.stream-list {
  display: grid;
  gap: 10px;
  padding: 0;
  list-style: none;
}

.stream-card {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr) auto auto auto;
  align-items: center;
  gap: 14px;
  padding: 16px 20px;
  transition: opacity 0.24s ease;
}

.stream-accent-bar {
  position: absolute;
  left: 0;
  top: 16px;
  bottom: 16px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--color-accent);
  transform: scaleY(0);
  transition: transform 0.25s cubic-bezier(0.22, 1, 0.36, 1);
}

.stream-card.is-focused .stream-accent-bar {
  transform: scaleY(1);
}

.stream-card.is-receded {
  opacity: 0.56;
}

.stream-date,
.stream-read {
  position: relative;
  z-index: 1;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.stream-body {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.stream-title {
  font-size: 16.5px;
  font-weight: 700;
  line-height: 1.4;
  transition: color 0.2s ease;
}

.stream-card:hover .stream-title {
  color: var(--color-accent);
}

.stream-excerpt {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 1;
  overflow: hidden;
  margin-top: 3px;
  font-size: 13px;
  color: var(--color-muted);
}

.stream-tag {
  position: relative;
  z-index: 1;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 12px;
  font-weight: 650;
  white-space: nowrap;
}

.stream-arrow {
  position: relative;
  z-index: 1;
  color: var(--color-muted);
  opacity: 0.45;
  transition: opacity 0.2s ease, color 0.2s ease;
}

.stream-card:hover .stream-arrow {
  opacity: 1;
  color: var(--color-accent);
}

.gallery-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.gallery-card {
  display: flex;
  flex-direction: column;
}

.gallery-visual {
  position: relative;
  aspect-ratio: 16 / 9;
  overflow: hidden;
  background-color: color-mix(in srgb, var(--color-accent-soft) 55%, var(--color-bg));
}

.gallery-visual img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.gallery-tag {
  position: absolute;
  top: 12px;
  left: 12px;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--glass-bg);
  backdrop-filter: blur(10px);
  border: 1px solid var(--glass-border);
  color: var(--color-text);
  font-size: 11.5px;
  font-weight: 650;
}

.gallery-copy {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 16px 18px 18px;
}

.gallery-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
}

.gallery-arrow {
  transition: color 0.2s ease;
}

.gallery-card:hover .gallery-arrow {
  color: var(--color-accent);
}

.gallery-title {
  font-size: 16.5px;
  line-height: 1.42;
}

.gallery-excerpt {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.6;
  color: var(--color-muted);
}

.capsule-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  margin-top: 34px;
}

.page-btn {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  cursor: pointer;
  transition: border-color 0.2s ease, color 0.2s ease;
}

.page-btn:not(:disabled):hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.page-btn:disabled {
  opacity: 0.36;
  cursor: not-allowed;
}

.page-indicator {
  padding: 0 12px;
  font-size: 12.5px;
  font-weight: 650;
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
}

@media (max-width: 900px) {
  .gallery-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 680px) {
  .year-section { grid-template-columns: 1fr; gap: 10px; }
  .year-rail { position: static; padding-top: 0; }
  .stream-card { grid-template-columns: minmax(0, 1fr) auto auto; gap: 4px 10px; padding: 14px 15px; }
  .stream-date { grid-column: 1 / -1; }
  .stream-read, .stream-excerpt { display: none; }
  .gallery-grid { grid-template-columns: 1fr; }
}
</style>
