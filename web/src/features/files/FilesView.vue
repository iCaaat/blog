<script setup>
import { ArrowLeft, ChevronDown, ChevronRight, Download, Folder, FolderOpen, LayoutGrid, List, Search, X } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { adminSession } from '../admin/adminSession.js'
import { adminFilesApi as api } from './adminFilesApi.js'
import FileEntries from './FileEntries.vue'
import { fileTypes, formatFile, saveFileDownload } from './filePresentation.js'
import { useFileIcons } from './useFileIcons.js'

const root = { path: '', name: '根目录' }
const validId = /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i
const route = useRoute()
const router = useRouter()
const folderQuery = computed(() => route.query.folder ?? '')
const location = ref(null)
const ancestors = computed(() => location.value?.trail ?? [root])
const folders = computed(() => location.value?.children ?? [])
const files = ref([])
const iconFor = useFileIcons(files)
const currentPath = computed(() => ancestors.value.at(-1).path)
const directoryLinks = computed(() => [...ancestors.value, ...folders.value])
const locationLoading = ref(false)
const filesLoading = ref(false)
const locationError = ref('')
const filesError = ref('')
const loading = computed(() => locationLoading.value || filesLoading.value)
const error = computed(() => locationError.value || filesError.value)
const reload = ref(0)
const page = ref(1)
const pages = ref(0)
const total = ref(0)
const search = ref('')
const query = computed(() => search.value.trim())
const searchTerm = ref('')
const visibleFolders = computed(() => folders.value.filter(({ name }) =>
  name.toLowerCase().includes(query.value.toLowerCase()),
))
const viewMode = ref('list')
const viewModes = [
  { id: 'list', name: '列表', icon: List },
  { id: 'grid', name: '图标', icon: LayoutGrid },
]
const details = ref(null)
const selectedFile = ref(null)
const downloading = ref(null)
const downloadError = ref('')
let downloadRequest

function folderLink(path) {
  return { name: 'files', query: path ? { folder: path } : {} }
}

function report(failure, fallback) {
  if (failure.status === 401) {
    adminSession.clear()
    router.replace({ name: 'admin-login', query: { redirect: route.fullPath } })
  }
  if (failure.status === 403) return '当前账号无权访问个人文件。'
  return failure instanceof TypeError ? fallback : failure.message || fallback
}

watch(folderQuery, () => {
  search.value = ''
  searchTerm.value = ''
  page.value = 1
  downloadRequest?.abort()
  downloadError.value = ''
  details.value?.close()
}, { flush: 'sync' })

watch(query, (value, _, onCleanup) => {
  const timer = setTimeout(() => {
    page.value = 1
    searchTerm.value = value
  }, 250)
  onCleanup(() => clearTimeout(timer))
})

watch([folderQuery, reload], async ([requested], _, onCleanup) => {
  const request = new AbortController()
  onCleanup(() => request.abort())
  locationLoading.value = true
  locationError.value = ''
  filesError.value = ''
  location.value = null
  files.value = []
  filesLoading.value = false
  try {
    if (requested && (typeof requested !== 'string' || !validId.test(requested))) {
      throw new Error('文件夹地址无效')
    }
    const id = requested ? requested.toLowerCase() : null
    const [trail, children] = await Promise.all([
      id ? api.folderPath(id, request.signal) : [],
      api.folders(id, request.signal),
    ])
    if (request.signal.aborted) return
    location.value = {
      id,
      trail: [root, ...trail.map((folder) => ({ ...folder, path: folder.id }))],
      children: children.map((folder) => ({
        ...folder, path: folder.id, modified: folder.createdAt.slice(0, 10),
      })),
    }
  } catch (failure) {
    if (!request.signal.aborted) locationError.value = report(failure, '读取目录失败，请重试。')
  } finally {
    if (!request.signal.aborted) locationLoading.value = false
  }
}, { immediate: true })

watch([location, page, searchTerm], async ([directory, currentPage, q], _, onCleanup) => {
  if (!directory) return
  const request = new AbortController()
  onCleanup(() => request.abort())
  filesLoading.value = true
  filesError.value = ''
  try {
    const result = await api.list({ folderId: directory.id, q, page: currentPage }, request.signal)
    if (request.signal.aborted) return
    if (currentPage > Math.max(1, result.pages)) {
      page.value = Math.max(1, result.pages)
      return
    }
    files.value = result.records.map(formatFile)
    pages.value = result.pages
    total.value = result.total
  } catch (failure) {
    if (!request.signal.aborted) {
      files.value = []
      filesError.value = report(failure, '读取文件失败，请重试。')
    }
  } finally {
    if (!request.signal.aborted) filesLoading.value = false
  }
}, { immediate: true })

function openDetails(file) {
  downloadError.value = ''
  selectedFile.value = file
  details.value.showModal()
}

async function download(file) {
  if (downloading.value) return
  const request = new AbortController()
  downloadRequest = request
  downloading.value = file.id
  downloadError.value = ''
  try {
    const blob = await api.download(file.id, request.signal)
    if (!request.signal.aborted) saveFileDownload(blob, file.name)
  } catch (failure) {
    if (!request.signal.aborted) downloadError.value = report(failure, '下载失败，请重试。')
  } finally {
    downloading.value = null
  }
}

onScopeDispose(() => downloadRequest?.abort())
</script>

<template>
  <div class="files-page">
    <header class="files-heading">
      <RouterLink class="text-link" :to="{ name: 'hub' }">
        <ArrowLeft :size="16" aria-hidden="true" /> 站点导航
      </RouterLink>
      <h1>个人文件</h1>
    </header>

    <div class="file-browser">
      <aside class="folder-sidebar">
        <h2 id="folder-heading">文件目录</h2>
        <nav aria-labelledby="folder-heading">
          <RouterLink
            v-for="folder in directoryLinks"
            :key="folder.path"
            :to="folderLink(folder.path)"
            custom
            v-slot="{ href, navigate }"
          >
            <a
              :href="href"
              :class="{ 'nested-folder': folder.parentId }"
              :aria-current="folder.path === currentPath ? 'location' : undefined"
              @click="navigate"
            >
              <component :is="folder.path === currentPath ? FolderOpen : Folder" :size="18" aria-hidden="true" />
              {{ folder.name }}
            </a>
          </RouterLink>
        </nav>
      </aside>

      <section class="file-content" aria-label="文件列表">
        <div class="file-toolbar">
          <div class="current-location">
            <nav class="breadcrumbs" aria-label="当前位置">
              <ol>
                <li v-for="folder in ancestors" :key="folder.path">
                  <ChevronRight v-if="folder.path" :size="14" aria-hidden="true" />
                  <span v-if="folder.path === currentPath" aria-current="location">{{ folder.name }}</span>
                  <RouterLink v-else :to="folderLink(folder.path)" aria-current-value="false">{{ folder.name }}</RouterLink>
                </li>
              </ol>
            </nav>
            <div class="folder-select">
              <FolderOpen :size="17" aria-hidden="true" />
              <select
                aria-label="选择文件夹"
                :value="currentPath"
                @change="router.push(folderLink($event.target.value))"
              >
                <option v-for="folder in directoryLinks" :key="folder.path" :value="folder.path">
                  {{ folder.parentId ? '↳ ' : '' }}{{ folder.name }}
                </option>
              </select>
              <ChevronDown :size="16" aria-hidden="true" />
            </div>
          </div>

          <div class="file-tools">
            <ElInput v-model="search" class="file-search" type="search" aria-label="搜索当前目录" placeholder="搜索当前目录" maxlength="255" clearable>
              <template #prefix><Search :size="16" aria-hidden="true" /></template>
            </ElInput>
            <div class="view-switch" role="group" aria-label="展示方式">
              <button
                v-for="mode in viewModes"
                :key="mode.id"
                type="button"
                :aria-label="`${mode.name}视图`"
                :aria-pressed="viewMode === mode.id"
                @click="viewMode = mode.id"
              >
                <component :is="mode.icon" :size="16" aria-hidden="true" />
                <span>{{ mode.name }}</span>
              </button>
            </div>
          </div>
        </div>

        <div v-if="error" class="file-empty">
          <p role="alert">{{ error }}</p>
          <div class="file-state-actions">
            <ElButton size="small" @click="reload += 1">重试</ElButton>
            <RouterLink v-if="folderQuery" class="text-link" :to="folderLink('')">返回根目录</RouterLink>
          </div>
        </div>
        <p v-else-if="loading || query !== searchTerm" class="file-empty" role="status">正在加载文件…</p>
        <FileEntries
          v-else-if="visibleFolders.length || files.length"
          :folders="visibleFolders"
          :files="files"
          :view-mode="viewMode"
          :folder-link="folderLink"
          :file-types="fileTypes"
          :icon-for="iconFor"
          @open="openDetails"
        >
          <template #actions="{ entry, folder }">
            <ElButton v-if="!folder" size="small" :aria-label="'下载 ' + entry.name" title="下载"
              :loading="downloading === entry.id" :disabled="Boolean(downloading)" @click="download(entry)">
              <Download :size="16" aria-hidden="true" />
            </ElButton>
          </template>
        </FileEntries>

        <div v-else class="file-empty">
          <span class="empty-icon"><component :is="query ? Search : FolderOpen" :size="24" aria-hidden="true" /></span>
          <p>{{ query ? '没有匹配的文件或文件夹' : '这个文件夹是空的' }}</p>
          <button v-if="query" class="text-link clear-search" type="button" @click="search = ''">清除搜索</button>
        </div>

        <p v-if="downloadError && !selectedFile" class="download-error" role="alert">{{ downloadError }}</p>
        <footer v-if="!error && !loading && query === searchTerm" class="file-count">
          <span role="status">{{ visibleFolders.length }} 个文件夹 · {{ total }} 个文件</span>
          <div v-if="pages > 1" class="file-state-actions" aria-label="文件分页">
            <ElButton size="small" :disabled="page <= 1" @click="page -= 1">上一页</ElButton>
            <span>{{ page }} / {{ pages }}</span>
            <ElButton size="small" :disabled="page >= pages" @click="page += 1">下一页</ElButton>
          </div>
        </footer>
      </section>
    </div>

    <dialog ref="details" class="file-details" aria-labelledby="details-heading" @close="selectedFile = null">
      <header class="details-heading">
        <h2 id="details-heading">文件详情</h2>
        <button class="close-details" type="button" aria-label="关闭文件详情" autofocus @click="details.close()">
          <X :size="20" aria-hidden="true" />
        </button>
      </header>
      <div v-if="selectedFile" class="details-body">
        <span class="details-icon">
          <img v-if="iconFor(selectedFile)" :src="iconFor(selectedFile)" alt="" />
          <component v-else :is="fileTypes[selectedFile.kind].icon" :size="30" aria-hidden="true" />
        </span>
        <h3>{{ selectedFile.name }}</h3>
        <dl class="file-properties">
          <div><dt>类型</dt><dd>{{ fileTypes[selectedFile.kind].label }}</dd></div>
          <div><dt>大小</dt><dd>{{ selectedFile.size }}</dd></div>
          <div><dt>更新时间</dt><dd><time :datetime="selectedFile.modified">{{ selectedFile.modified }}</time></dd></div>
          <div><dt>位置</dt><dd>{{ ancestors.map(({ name }) => name).join(' / ') }}</dd></div>
        </dl>
        <p v-if="downloadError" class="download-error" role="alert">{{ downloadError }}</p>
        <ElButton type="primary" :loading="downloading === selectedFile.id" :disabled="Boolean(downloading)"
          @click="download(selectedFile)"><Download :size="16" aria-hidden="true" /> 下载</ElButton>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.files-page { padding-block: clamp(26px, 4vw, 56px) clamp(38px, 7vw, 84px); }
.files-heading { margin-bottom: 24px; }
.files-heading h1 { margin-top: 8px; font-size: clamp(36px, 5vw, 54px); }
.file-browser {
  display: grid;
  grid-template-columns: minmax(162px, .26fr) minmax(0, 1fr);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.folder-sidebar {
  padding: 24px 15px;
  border-right: 1px solid var(--color-border);
  border-radius: var(--radius-card) 0 0 var(--radius-card);
  background: color-mix(in srgb, var(--color-bg) 75%, var(--color-surface));
}
.folder-sidebar h2 {
  margin: 0 10px 13px;
  color: var(--color-muted);
  font-size: 13px;
}
.folder-sidebar nav { display: grid; gap: 4px; }
.folder-sidebar a {
  display: flex;
  min-height: 41px;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 6px;
  font-size: 14px;
  overflow-wrap: anywhere;
}
.folder-sidebar svg { flex-shrink: 0; }
.folder-sidebar a:hover,
.folder-sidebar a[aria-current] {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.folder-sidebar a[aria-current] { font-weight: 750; }
.folder-sidebar .nested-folder { padding-inline-start: 28px; }
.file-content { min-width: 0; container-type: inline-size; }
.file-toolbar {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 15px;
  padding: 16px 20px;
}
.current-location { min-width: 0; }
.breadcrumbs ol, .breadcrumbs li { display: flex; align-items: center; gap: 7px; }
.breadcrumbs ol { flex-wrap: wrap; padding: 0; list-style: none; }
.breadcrumbs a { color: var(--color-accent); font-size: 14px; }
.breadcrumbs a:hover { text-decoration: underline; text-underline-offset: 3px; }
.breadcrumbs li { min-width: 0; overflow-wrap: anywhere; }
.breadcrumbs li > span { font-weight: 750; font-size: 15px; }
.breadcrumbs svg { color: var(--color-muted); }
.folder-select { display: none; }
.file-tools, .view-switch, .file-state-actions { display: flex; align-items: center; }
.file-tools { flex-wrap: wrap; gap: 8px; }
.file-toolbar .file-search { flex: 0 1 196px; width: 196px; }
.file-state-actions { gap: 8px; flex-wrap: wrap; justify-content: center; }
.file-state-actions :deep(.el-button) { margin: 0; }
.view-switch {
  padding: 2px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-bg);
}
.view-switch button {
  display: flex;
  align-items: center;
  gap: 4px;
  min-height: 30px;
  padding: 0 7px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--color-muted);
  font-size: 13px;
  cursor: pointer;
}
.view-switch button:hover, .view-switch button[aria-pressed='true'] { color: var(--color-accent); }
.view-switch button[aria-pressed='true'] { background: var(--color-accent-soft); font-weight: 750; }
.file-search :deep(.el-input__wrapper) {
  min-height: 36px;
  font-family: var(--font-ui);
  --el-input-bg-color: var(--color-surface);
  --el-input-border-color: var(--color-border);
}
.file-search :deep(.el-input__prefix),
.file-search :deep(.el-input__inner::placeholder) { color: var(--color-muted); }
.file-count {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  padding: 10px 20px;
  border-top: 1px solid var(--color-border);
  color: var(--color-muted);
  font-size: 13px;
}
.file-empty {
  display: grid;
  justify-items: center;
  align-content: center;
  min-height: 235px;
  gap: 10px;
  padding: 20px;
  border-top: 1px solid var(--color-border);
  color: var(--color-muted);
  text-align: center;
}
.empty-icon, .details-icon {
  display: grid;
  place-items: center;
  width: 54px;
  height: 54px;
  border-radius: 12px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.clear-search { padding: 0; border: 0; background: none; cursor: pointer; }
.download-error { margin: 10px 20px; color: var(--el-color-danger); overflow-wrap: anywhere; }
.file-details {
  position: fixed;
  inset: 0 0 0 auto;
  width: min(420px, 100%);
  max-width: 100%;
  height: 100dvh;
  max-height: 100dvh;
  margin: 0;
  padding: 0;
  border: 0;
  border-left: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
}
.file-details[open] { overflow-y: auto; }
.file-details::backdrop { background: rgb(12 18 15 / 53%); }
.details-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 17px 21px;
  border-bottom: 1px solid var(--color-border);
}
.details-heading h2 { font-size: 19px; }
.close-details {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: var(--color-bg);
  color: var(--color-muted);
  cursor: pointer;
}
.close-details:hover { color: var(--color-accent); background: var(--color-accent-soft); }
.details-body { padding: 22px 21px; }
.details-icon img { width: 30px; height: 30px; object-fit: contain; }
.details-body > .el-button { margin-top: 16px; }
.details-body .download-error { margin-inline: 0; }
.details-body h3 { margin-top: 18px; font-size: 23px; overflow-wrap: anywhere; }
.file-properties { margin: 20px 0 0; }
.file-properties div {
  display: grid;
  grid-template-columns: 85px minmax(0, 1fr);
  gap: 12px;
  padding-block: 10px;
  border-top: 1px solid var(--color-border);
  font-size: 14px;
}
.file-properties dt { color: var(--color-muted); }
.file-properties dd { margin: 0; overflow-wrap: anywhere; }

@media (max-width: 740px) {
  .file-browser { grid-template-columns: 1fr; }
  .folder-sidebar { display: none; }
  .file-toolbar { align-items: stretch; flex-direction: column; padding: 14px; gap: 10px; }
  .current-location { display: grid; gap: 10px; }
  .folder-select { display: grid; position: relative; align-items: center; }
  .folder-select select {
    width: 100%;
    min-height: 38px;
    padding-inline: 34px 30px;
    border: 1px solid var(--color-border);
    border-radius: 5px;
    appearance: none;
    background: var(--color-bg);
    font-size: 14px;
  }
  .folder-select svg { position: absolute; left: 10px; color: var(--color-accent); pointer-events: none; }
  .folder-select svg:last-child { right: 10px; left: auto; }
  .file-tools { justify-content: space-between; }
  .file-toolbar .file-search { flex: 0 0 100%; width: 100%; }
}

@media (max-width: 530px) {
  .file-count { padding-inline: 14px; }
}

@media (max-width: 370px) {
  .view-switch button { padding-inline: 6px; }
  .view-switch span { display: none; }
}
</style>
