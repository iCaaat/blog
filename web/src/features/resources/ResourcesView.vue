<script setup>
import { ArrowLeft, ArrowUpRight, Download, HardDriveDownload, Search } from '@lucide/vue'
import { ElButton, ElInput, ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { publicDownloadUrl } from '../files/adminFilesApi.js'
import { fetchResources } from './resourcesApi.js'
import { apiUrl } from '../../api/http.js'
import ToolIcon from './ToolIcon.vue'
import { hasTag, tagOptions } from './tags.js'
import { splitPlatforms } from './platforms.js'

const resources = ref([])
const loading = ref(false)
const error = ref('')
const attempt = ref(0)
const resourceCategories = computed(() => [...new Set(resources.value.map(({ category }) => category))])
const types = [
  { id: 'all', name: '全部类型' },
  { id: 'SOFTWARE', name: '软件' },
  { id: 'WEB', name: '网页' },
]
const category = ref('')
const selectedTag = ref('')
const tags = computed(() => tagOptions(resources.value))
const type = ref('all')
const search = ref('')
const searchInput = ref(null)
const query = computed(() => search.value.trim().toLowerCase())
const hasFilters = computed(() => Boolean(category.value || selectedTag.value || type.value !== 'all' || query.value))
const isSoftware = (item) => item.type === 'SOFTWARE'

const matches = computed(() => resources.value.filter((item) => {
  if (category.value && item.category !== category.value) return false
  if (!hasTag(item, selectedTag.value)) return false
  if (type.value !== 'all' && item.type !== type.value) return false
  return !query.value || [item.name, item.category, item.description, item.platforms, ...(item.tags ?? [])]
    .some((value) => value?.toLowerCase().includes(query.value))
}))

watch(attempt, async (_, __, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  error.value = ''
  try {
    const result = await fetchResources(controller.signal)
    if (!controller.signal.aborted) resources.value = result
  } catch {
    if (!controller.signal.aborted) error.value = '暂时无法读取工具收藏。'
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

function resetFilters() {
  category.value = ''
  selectedTag.value = ''
  type.value = 'all'
  search.value = ''
  searchInput.value?.focus()
}

async function downloadFromSite(item) {
  const missingMessage = item.downloadUrl
    ? '本站暂未提供该软件的安装包，请使用官方下载。'
    : '本站暂未提供该软件的安装包。'

  if (!item.installerFileId) {
    ElMessage.error(missingMessage)
    return
  }

  try {
    const installer = publicDownloadUrl(item.installerFileId)
    const response = await fetch(installer, { method: 'HEAD', redirect: 'error', cache: 'no-store' })
    if (!response.ok || response.headers.get('content-type')?.includes('text/html')) {
      ElMessage.error(missingMessage)
      return
    }

    const link = document.createElement('a')
    link.href = installer
    link.download = ''
    document.body.append(link)
    link.click()
    link.remove()
  } catch {
    ElMessage.error(missingMessage)
  }
}
</script>

<template>
  <div class="resources-page">
    <header class="resources-heading">
      <RouterLink class="text-link" :to="{ name: 'hub' }">
        <ArrowLeft :size="16" aria-hidden="true" /> 站点导航
      </RouterLink>
      <div class="heading-row">
        <div>
          <h1>工具收藏</h1>
          <p>按用途整理的软件与网页。</p>
        </div>
        <ElInput
          ref="searchInput"
          v-model="search"
          class="resource-search"
          type="search"
          aria-label="搜索工具"
          placeholder="搜索名称、用途、平台或标签"
        >
          <template #prefix><Search :size="17" aria-hidden="true" /></template>
        </ElInput>
      </div>
    </header>

    <div class="resources-toolbar">
      <div class="category-options" role="group" aria-label="用途分类">
        <button type="button" :aria-pressed="!category" @click="category = ''">全部</button>
        <button
          v-for="option in resourceCategories"
          :key="option"
          type="button"
          :aria-pressed="category === option"
          @click="category = option"
        >{{ option }}</button>
      </div>
      <div class="type-options" role="group" aria-label="工具类型">
        <button
          v-for="option in types"
          :key="option.id"
          type="button"
          :aria-pressed="type === option.id"
          @click="type = option.id"
        >{{ option.name }}</button>
      </div>
    </div>

    <div v-if="tags.length" class="tag-options" role="group" aria-label="按标签筛选工具">
      <button type="button" :aria-pressed="!selectedTag" @click="selectedTag = ''">全部标签</button>
      <button v-for="tag in tags" :key="tag" type="button" :aria-pressed="selectedTag.toLowerCase() === tag.toLowerCase()"
        @click="selectedTag = tag">{{ tag }}</button>
    </div>

    <p v-if="loading" class="resource-empty" role="status">正在读取工具收藏…</p>
    <div v-else-if="error" class="resource-empty">
      <p role="alert">{{ error }}</p>
      <ElButton @click="attempt += 1">重试</ElButton>
    </div>
    <p v-else class="resource-count" role="status">{{ matches.length }} 个工具</p>
    <ul v-if="!loading && !error && matches.length" class="resource-grid" role="list" aria-label="工具列表">
      <li v-for="item in matches" :key="item.id" class="resource-card">
        <div class="card-heading">
          <ToolIcon :src="item.iconUrl ? apiUrl(`/resources/${item.id}/icon`) : ''" :software="isSoftware(item)" lazy />
          <span class="resource-category">{{ item.category }}</span>
        </div>
        <h2>{{ item.name }} <span v-if="item.version" class="resource-version">{{ item.version }}</span></h2>
        <p class="resource-description">{{ item.description }}</p>
        <p v-if="item.platforms" class="resource-platforms">{{ splitPlatforms(item.platforms).join(' · ') }}</p>
        <div v-if="item.tags?.length" class="card-tags">
          <button v-for="tag in item.tags" :key="tag" type="button" :aria-label="'按标签筛选：' + tag"
            @click="selectedTag = tag">{{ tag }}</button>
        </div>
        <div class="resource-links">
          <a v-if="item.downloadUrl" class="resource-link" :href="item.downloadUrl" target="_blank" rel="noopener noreferrer">
            <Download :size="15" aria-hidden="true" /> 官方下载
          </a>
          <button v-if="isSoftware(item)" class="resource-link site-download" type="button" @click="downloadFromSite(item)">
            <HardDriveDownload :size="15" aria-hidden="true" /> 本站下载
          </button>
          <a v-if="item.websiteUrl" class="resource-link" :href="item.websiteUrl" target="_blank" rel="noopener noreferrer">
            访问网站 <ArrowUpRight :size="15" aria-hidden="true" />
          </a>
        </div>
      </li>
    </ul>
    <div v-else-if="!loading && !error" class="resource-empty">
      <span class="resource-icon"><Search :size="23" aria-hidden="true" /></span>
      <p>{{ hasFilters ? '没有找到匹配的工具' : '暂时没有收藏的工具' }}</p>
      <button v-if="hasFilters" class="text-link" type="button" @click="resetFilters">清除筛选</button>
    </div>
  </div>
</template>

<style scoped>
.resources-page { padding-block: clamp(28px, 4vw, 54px) clamp(44px, 6vw, 80px); }
.resources-heading h1 { margin-top: 7px; font-size: clamp(36px, 5vw, 55px); }
.heading-row {
  display: flex;
  justify-content: space-between;
  align-items: end;
  gap: 20px;
  margin-bottom: 24px;
}
.heading-row p { margin-top: 6px; color: var(--color-muted); }
.heading-row .resource-search { flex: 0 1 270px; width: min(270px, 100%); }
.resource-search :deep(.el-input__wrapper) {
  min-height: 42px;
  --el-input-bg-color: var(--color-surface);
  --el-input-border-color: var(--color-border);
}
.resource-search :deep(.el-input__inner::placeholder),
.resource-search :deep(.el-input__prefix) { color: var(--color-muted); }
.resources-toolbar {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px 18px;
  padding-block: 13px;
  border-block: 1px solid var(--color-border);
}
.category-options, .type-options { display: flex; flex-wrap: wrap; gap: 6px; }
.category-options button, .type-options button {
  min-height: 34px;
  padding: 4px 12px;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 650;
  cursor: pointer;
}
.category-options button:hover, .type-options button:hover { color: var(--color-accent); }
.category-options button[aria-pressed='true'] {
  border-color: var(--color-accent);
  background: var(--color-accent);
  color: var(--color-on-accent);
}
.type-options {
  gap: 2px;
  padding: 2px;
  border: 1px solid var(--color-border);
  border-radius: 7px;
}
.type-options button { min-height: 30px; padding-inline: 9px; border-radius: 4px; }
.type-options button[aria-pressed='true'] { background: var(--color-accent-soft); color: var(--color-accent); }
.tag-options, .card-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.tag-options { margin-top: 12px; }
.tag-options button, .card-tags button {
  padding: 4px 10px; border: 1px solid var(--color-border); border-radius: 12px;
  max-width: 100%; overflow-wrap: anywhere; background: var(--color-surface); color: var(--color-muted); cursor: pointer;
}
.tag-options button[aria-pressed="true"], .card-tags button:hover { background: var(--color-accent-soft); color: var(--color-accent); }
.card-tags button { font-size: 12px; }
.resource-count { margin-block: 13px 10px; color: var(--color-muted); font-size: 13px; }
.resource-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  padding: 0;
  list-style: none;
}
.resource-card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: clamp(14px, 2vw, 20px);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.card-heading { display: flex; justify-content: space-between; align-items: start; gap: 8px; margin-bottom: 12px; }
.resource-icon {
  display: grid;
  flex: 0 0 auto;
  width: 46px;
  height: 46px;
  place-items: center;
  border-radius: var(--radius-brand);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.resource-category {
  padding: 2px 8px;
  border: 1px solid var(--color-border);
  border-radius: 99px;
  color: var(--color-muted);
  font-size: 12px;
}
.resource-card h2 { font-size: 22px; overflow-wrap: anywhere; }
.resource-description { flex: 1; margin-block: 8px 12px; color: var(--color-text); font-size: 14px; }
.resource-platforms { color: var(--color-muted); font-size: 12px; }
.resource-version { color: var(--color-muted); font-size: 12px; font-weight: 500; overflow-wrap: anywhere; }
.resource-links {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  margin-top: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--color-border);
}
.resource-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 30px;
  color: var(--color-accent);
  font-size: 13px;
  font-weight: 750;
}
.resource-link:hover { text-decoration: underline; text-underline-offset: 3px; }
.site-download { padding: 0; border: 0; background: none; cursor: pointer; }
.resource-empty {
  display: grid;
  justify-items: center;
  align-content: center;
  min-height: 200px;
  gap: 10px;
  padding: 20px;
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-card);
  color: var(--color-muted);
  text-align: center;
}
.resource-empty button { padding: 0; border: 0; background: none; cursor: pointer; }

@media (max-width: 900px) {
  .resource-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 600px) {
  .heading-row { align-items: stretch; flex-direction: column; gap: 14px; margin-bottom: 17px; }
  .heading-row .resource-search { flex: 0 1 auto; width: 100%; }
  .category-options button { padding-inline: 8px; }
  .resource-grid { grid-template-columns: 1fr; gap: 10px; }
}
</style>
