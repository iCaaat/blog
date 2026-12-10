<script setup>
import { Download, File, FileCode, FileText, Folder, FolderOpen, FolderPlus, Image, LayoutGrid, List, Search, Upload } from '@lucide/vue'
import { ElButton, ElDialog, ElInput, ElMessage, ElProgress } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/progress/style/css'
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import FileActions from './FileActions.vue'
import FileEntries from './FileEntries.vue'
import FolderPicker from './FolderPicker.vue'
import { adminFilesApi as api, publicDownloadUrl } from './adminFilesApi'
import { adminSession } from '../admin/adminSession'

const fileTypes = {
  markdown: { label: 'Markdown', icon: FileCode },
  text: { label: '文本文档', icon: FileText },
  pdf: { label: 'PDF 文档', icon: FileText },
  image: { label: '图片', icon: Image },
  file: { label: '文件', icon: File },
}
const viewModes = [
  { id: 'list', name: '列表', icon: List },
  { id: 'grid', name: '图标', icon: LayoutGrid },
]
const actionTitles = {
  create: '新建文件夹', rename: '重命名文件', move: '移动文件',
  visibility: '更改可见性', remove: '删除文件', copy: '公开下载链接',
}
const root = { path: '', name: '根目录' }
const validFolderId = /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/
const route = useRoute()
const router = useRouter()
const routeFolder = computed(() => route.query.folder ?? '')
const folders = ref([])
const ancestors = ref([root])
const folderId = computed(() => ancestors.value.at(-1).id ?? null)
const foundFiles = ref([])
const total = ref(0)
const pages = ref(0)
const page = ref(1)
const viewMode = ref('list')
const search = ref('')
const query = computed(() => search.value.trim())
const searchTerm = ref('')
const reload = ref(0)
const loading = ref(false)
const listError = ref('')
const field = ref(null)
const upload = ref(null)
const operation = ref(null)
const operationOpen = ref(false)
const busy = ref(false)
const operationError = ref('')
const name = ref('')
const destination = ref(null)
const destinationReady = ref(false)
const selected = ref(null)
const detailsOpen = ref(false)
const previewUrl = ref('')
const previewError = ref('')
const previewLoading = ref(false)
const downloading = ref(false)
let previewRequest

const displayedFolders = computed(() => folders.value.filter(({ name }) =>
  name.toLowerCase().includes(query.value.toLowerCase()),
))

function folderLink(path) {
  return { name: 'admin-files', query: path ? { folder: path } : {} }
}

function report(error, fallback) {
  if (error.status === 401) {
    adminSession.clear()
    ElMessage.warning('登录已过期，请重新登录')
    router.replace({ name: 'admin-login', query: { redirect: route.fullPath } })
  }
  return error.status || !(error instanceof TypeError) ? error.message || fallback : fallback
}

function formatFile(file) {
  const type = file.contentType
  const kind = type.startsWith('image/') ? 'image'
    : type === 'application/pdf' ? 'pdf'
      : file.name.toLowerCase().endsWith('.md') ? 'markdown'
        : type.startsWith('text/') ? 'text' : 'file'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  let bytes = file.sizeBytes
  let unit = 0
  while (bytes >= 1024 && unit < units.length - 1) {
    bytes /= 1024
    unit += 1
  }
  return {
    ...file, kind, size: `${Number(bytes.toFixed(unit ? 1 : 0))} ${units[unit]}`,
    modified: file.updatedAt.slice(0, 10),
    access: file.visibility === 'PUBLIC' ? '公开' : '私有',
  }
}

async function readLocation(path, signal) {
  const ids = path === '' ? [] : typeof path === 'string' ? path.split('/') : ['']
  if (ids.some((id) => !validFolderId.test(id))) throw new Error('文件夹地址无效')
  const trail = [root]
  let children = await api.folders(null, signal)
  for (const id of ids) {
    const child = children.find((folder) => folder.id === id)
    if (!child) throw new Error('找不到这个文件夹')
    const parent = trail.at(-1).path
    trail.push({ ...child, path: parent ? `${parent}/${id}` : id })
    children = await api.folders(id, signal)
  }
  return { trail, children }
}

watch(routeFolder, () => {
  search.value = ''
  searchTerm.value = ''
  page.value = 1
  detailsOpen.value = false
  if (!busy.value) operationOpen.value = false
}, { flush: 'sync' })

watch(query, (value, _oldValue, onCleanup) => {
  const timer = setTimeout(() => {
    page.value = 1
    searchTerm.value = value
  }, 250)
  onCleanup(() => clearTimeout(timer))
})

watch([routeFolder, reload], async ([path], _previous, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  listError.value = ''
  try {
    const { trail, children } = await readLocation(path, controller.signal)
    if (controller.signal.aborted) return
    ancestors.value = trail
    folders.value = children.map((folder) => ({
      ...folder,
      path: path ? `${path}/${folder.id}` : folder.id,
      modified: folder.createdAt.slice(0, 10),
    }))
  } catch (error) {
    if (!controller.signal.aborted) listError.value = report(error, '读取目录失败')
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

const filesLoading = ref(false)
const filesError = ref('')
watch([routeFolder, page, searchTerm, reload, loading], async ([path, currentPage, q, _revision, pending], _previous, onCleanup) => {
  if (pending || path !== ancestors.value.at(-1).path || listError.value) return
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  filesLoading.value = true
  filesError.value = ''
  try {
    const result = await api.list({ folderId: folderId.value, q, page: currentPage }, controller.signal)
    if (controller.signal.aborted) return
    if (currentPage > 1 && currentPage > result.pages) {
      page.value = Math.max(1, result.pages)
      return
    }
    foundFiles.value = result.records.map(formatFile)
    total.value = result.total
    pages.value = result.pages
  } catch (error) {
    if (!controller.signal.aborted) filesError.value = report(error, '读取文件失败')
  } finally {
    if (!controller.signal.aborted) filesLoading.value = false
  }
}, { immediate: true })

async function uploadFile(event) {
  const [file] = event.target.files
  event.target.value = ''
  if (!file || upload.value) return
  const currentPath = ancestors.value.at(-1).path
  const currentId = folderId.value
  upload.value = { name: file.name, percent: 0 }
  try {
    await api.upload(file, currentId, (percent) => { upload.value.percent = percent })
    if (currentPath === routeFolder.value) {
      search.value = ''
      searchTerm.value = ''
      page.value = 1
      reload.value += 1
    }
    ElMessage.success('文件已上传')
  } catch (error) {
    ElMessage.error(report(error, '上传失败'))
  } finally {
    upload.value = null
  }
}

function resetPreview() {
  previewRequest?.abort()
  previewRequest = null
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
  previewError.value = ''
  previewLoading.value = false
}

async function loadPreview() {
  resetPreview()
  const file = selected.value
  if (!file?.previewUrl) return
  const request = new AbortController()
  previewRequest = request
  previewLoading.value = true
  try {
    const image = await api.preview(file.id, request.signal)
    if (!request.signal.aborted) previewUrl.value = URL.createObjectURL(image)
  } catch (error) {
    if (!request.signal.aborted) previewError.value = report(error, '预览加载失败')
  } finally {
    if (!request.signal.aborted) previewLoading.value = false
  }
}

function openDetails(file) {
  selected.value = file
  detailsOpen.value = true
  loadPreview()
}

watch(detailsOpen, (open) => {
  if (!open) resetPreview()
})
onBeforeUnmount(resetPreview)

async function download(file) {
  if (file.visibility === 'PUBLIC') {
    const anchor = document.createElement('a')
    anchor.href = publicDownloadUrl(file.id)
    anchor.click()
    return
  }
  if (downloading.value) return
  downloading.value = true
  try {
    const blob = await api.download(file.id)
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = file.name
    anchor.click()
    setTimeout(() => URL.revokeObjectURL(url), 60_000)
  } catch (error) {
    ElMessage.error(report(error, '下载失败'))
  } finally {
    downloading.value = false
  }
}

function openOperation(id, file = null) {
  operation.value = { id, file, folderId: folderId.value }
  operationError.value = ''
  name.value = id === 'rename' ? file.name : ''
  destination.value = null
  destinationReady.value = false
  operationOpen.value = true
}

async function copyLink(file) {
  try {
    await navigator.clipboard.writeText(publicDownloadUrl(file.id))
    ElMessage.success('已复制公开下载链接')
  } catch {
    openOperation('copy', file)
  }
}

function handleAction(id, file) {
  if (id === 'download') return download(file)
  if (id === 'copy') return copyLink(file)
  openOperation(id, file)
}

const submittingName = computed(() => ['create', 'rename'].includes(operation.value?.id))
const canSubmit = computed(() => {
  if (busy.value || !operation.value) return false
  if (submittingName.value) return Boolean(name.value.trim())
  if (operation.value.id === 'move') return destinationReady.value && destination.value !== operation.value.file.folderId
  return true
})

async function submitOperation() {
  if (!canSubmit.value) return
  const { id, file, folderId: parentId } = operation.value
  busy.value = true
  operationError.value = ''
  try {
    switch (id) {
      case 'create':
        await api.createFolder(parentId, name.value.trim())
        search.value = ''
        searchTerm.value = ''
        page.value = 1
        break
      case 'rename':
        await api.rename(file.id, name.value.trim())
        break
      case 'move':
        await api.move(file.id, destination.value)
        break
      case 'visibility':
        await api.setVisibility(file.id, file.visibility === 'PUBLIC' ? 'PRIVATE' : 'PUBLIC')
        break
      case 'remove':
        await api.remove(file.id)
        break
    }
    operationOpen.value = false
    reload.value += 1
    ElMessage.success(id === 'create' ? '文件夹已创建' : '文件操作已完成')
  } catch (error) {
    operationError.value = report(error, '操作失败，请重试')
    if (id === 'remove') reload.value += 1
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="admin-files">
    <header class="files-heading">
      <h1>个人文件</h1>
    </header>

    <section class="file-browser" aria-label="文件管理">
      <div class="file-toolbar">
        <nav aria-label="当前位置" class="breadcrumbs">
          <ol>
            <li v-for="(folder, index) in ancestors" :key="folder.path">
              <span v-if="index" class="separator" aria-hidden="true">/</span>
              <span v-if="index === ancestors.length - 1" aria-current="location">{{ folder.name }}</span>
              <RouterLink v-else :to="folderLink(folder.path)" aria-current-value="false">{{ folder.name }}</RouterLink>
            </li>
          </ol>
        </nav>
        <div class="file-tools">
          <ElInput v-model="search" class="file-search" type="search" aria-label="搜索当前目录" placeholder="搜索当前目录" maxlength="255" clearable>
            <template #prefix><Search :size="16" aria-hidden="true" /></template>
          </ElInput>
          <div class="view-switch" role="group" aria-label="展示方式">
            <button
              v-for="mode in viewModes" :key="mode.id"
              type="button" :aria-label="`${mode.name}视图`" :title="mode.name"
              :aria-pressed="viewMode === mode.id" @click="viewMode = mode.id"
            >
              <component :is="mode.icon" :size="17" aria-hidden="true" />
            </button>
          </div>
          <div class="file-management">
            <ElButton :disabled="loading || Boolean(listError)" @click="openOperation('create')">
              <FolderPlus :size="16" aria-hidden="true" /> 新建文件夹
            </ElButton>
            <ElButton type="primary" :disabled="loading || Boolean(upload) || Boolean(listError)" @click="field.click()">
              <Upload :size="16" aria-hidden="true" /> 上传
            </ElButton>
            <input ref="field" type="file" hidden @change="uploadFile" />
          </div>
        </div>
      </div>

      <div v-if="upload" class="upload-progress" role="status">
        <span>{{ upload.percent === 100 ? '服务器正在保存' : '正在上传' }} · {{ upload.name }}</span>
        <ElProgress :indeterminate="upload.percent === null" :percentage="upload.percent ?? 0" :show-text="upload.percent !== null" />
      </div>

      <div v-if="listError || filesError" class="file-state">
        <p role="alert">{{ listError || filesError }}</p>
        <div class="state-actions">
          <ElButton @click="reload += 1">重试</ElButton>
          <RouterLink v-if="routeFolder" class="text-link" :to="folderLink('')">返回根目录</RouterLink>
        </div>
      </div>
      <p v-else-if="loading || filesLoading" class="file-state" role="status">正在加载…</p>
      <div v-else-if="displayedFolders.length || foundFiles.length" class="entries">
        <FileEntries :folders="displayedFolders" :files="foundFiles" :view-mode="viewMode"
          :folder-link="folderLink" :file-types="fileTypes" @open="openDetails">
          <template #actions="{ entry, folder }">
            <FileActions v-if="!folder" :name="entry.name" managed :is-public="entry.visibility === 'PUBLIC'"
              @choose="(action) => handleAction(action, entry)" />
          </template>
        </FileEntries>
      </div>
      <div v-else class="file-state">
        <component :is="query ? Search : FolderOpen" :size="24" aria-hidden="true" />
        <p>{{ query ? '没有匹配的文件或文件夹' : '这个文件夹是空的' }}</p>
        <button v-if="query" class="text-link" type="button" @click="search = ''">清除搜索</button>
      </div>

      <footer v-if="!loading && !filesLoading && !listError && !filesError" class="file-footer">
        <span role="status">{{ displayedFolders.length }} 个文件夹 · {{ total }} 个文件</span>
        <div v-if="pages > 1" class="state-actions" aria-label="文件分页">
          <ElButton size="small" :disabled="page <= 1" @click="page -= 1">上一页</ElButton>
          <span>{{ page }} / {{ pages }}</span>
          <ElButton size="small" :disabled="page >= pages" @click="page += 1">下一页</ElButton>
        </div>
      </footer>
    </section>

    <ElDialog v-model="detailsOpen" title="文件详情" width="min(500px, calc(100% - 32px))" append-to-body>
      <div v-if="selected" class="file-detail">
        <h2>{{ selected.name }}</h2>
        <img v-if="previewUrl" class="preview-image" :src="previewUrl" :alt="selected.name" />
        <p v-else-if="previewLoading" role="status">正在加载图片…</p>
        <div v-else-if="previewError" class="state-actions">
          <p role="alert">{{ previewError }}</p><ElButton size="small" @click="loadPreview">重试预览</ElButton>
        </div>
        <dl>
          <dt>类型</dt><dd>{{ selected.contentType }}</dd>
          <dt>大小</dt><dd>{{ selected.size }}</dd>
          <dt>可见性</dt><dd>{{ selected.access }}</dd>
          <dt>更新日期</dt><dd>{{ selected.modified }}</dd>
        </dl>
        <ElButton type="primary" :loading="downloading" @click="download(selected)">
          <Download :size="16" aria-hidden="true" /> 下载
        </ElButton>
      </div>
    </ElDialog>

    <ElDialog v-model="operationOpen" :title="actionTitles[operation?.id]"
      width="min(460px, calc(100% - 32px))" append-to-body :show-close="!busy"
      :close-on-click-modal="!busy" :close-on-press-escape="!busy">
      <form v-if="operation" class="operation-form" @submit.prevent="submitOperation">
        <template v-if="submittingName">
          <label for="file-operation-name">{{ operation.id === 'create' ? '文件夹名称' : '文件名称' }}</label>
          <ElInput id="file-operation-name" v-model="name" maxlength="255" :disabled="busy" />
        </template>
        <FolderPicker v-else-if="operation.id === 'move' && operationOpen" v-model="destination"
          :disabled="busy" @ready="destinationReady = $event" @error="report($event, '读取目录失败')" />
        <p v-else-if="operation.id === 'visibility'">
          {{ operation.file.visibility === 'PUBLIC'
            ? `将「${operation.file.name}」转为私有后，公开下载链接将失效。`
            : `将「${operation.file.name}」设为公开后，任何拿到链接的人都可以下载。` }}
        </p>
        <p v-else-if="operation.id === 'remove'">确定删除「{{ operation.file.name }}」？删除后无法恢复。</p>
        <ElInput v-else aria-label="公开下载链接" :model-value="publicDownloadUrl(operation.file.id)" readonly />
        <p v-if="operationError" class="operation-error" role="alert">{{ operationError }}</p>
        <div class="operation-buttons">
          <ElButton :disabled="busy" @click="operationOpen = false">{{ operation.id === 'copy' ? '关闭' : '取消' }}</ElButton>
          <ElButton v-if="operation.id !== 'copy'" native-type="submit"
            :type="operation.id === 'remove' ? 'danger' : 'primary'" :loading="busy" :disabled="!canSubmit">
            {{ operation.id === 'remove' ? '删除' : '确认' }}
          </ElButton>
        </div>
      </form>
    </ElDialog>
  </div>
</template>

<style scoped>
.files-heading { margin-bottom: 18px; }
.files-heading h1 { font-size: 30px; }
.file-browser { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-card); background: var(--color-surface); }
.file-toolbar { display: grid; gap: 14px; padding: 16px; }
.breadcrumbs ol { display: flex; flex-wrap: wrap; align-items: center; gap: 6px 9px; list-style: none; padding: 0; }
.breadcrumbs li { display: flex; min-width: 0; gap: 9px; align-items: baseline; font-size: 14px; overflow-wrap: anywhere; }
.breadcrumbs a { color: var(--color-accent); }
.breadcrumbs a:hover { text-decoration: underline; }
.breadcrumbs [aria-current] { font-weight: 700; }
.separator { color: var(--color-muted); }
.file-tools, .file-management, .view-switch, .state-actions { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
.file-management { margin-left: auto; }
.file-management :deep(.el-button), .state-actions :deep(.el-button) { margin: 0; }
.file-management :deep(.el-button span), .file-detail :deep(.el-button span) { gap: 5px; }
.file-search { flex: 1 1 160px; width: auto; min-width: min(160px, 100%); max-width: 320px; }
.view-switch { flex-wrap: nowrap; padding: 2px; gap: 2px; border: 1px solid var(--color-border); border-radius: 6px; background: var(--color-bg); }
.view-switch button { display: grid; place-items: center; width: 34px; height: 28px; padding: 0; border: 0; border-radius: 4px; background: transparent; color: var(--color-muted); cursor: pointer; }
.view-switch button:hover, .view-switch button[aria-pressed='true'] { background: var(--color-accent-soft); color: var(--color-accent); }
.entries { container-type: inline-size; }
.file-state { display: grid; min-height: 180px; align-content: center; justify-items: center; gap: 8px; text-align: center; }
.file-state .text-link { border: 0; padding: 0; background: transparent; cursor: pointer; }
.upload-progress, .file-footer, .file-state { border-top: 1px solid var(--color-border); color: var(--color-muted); padding: 12px 16px; font-size: 13px; }
.upload-progress { display: grid; gap: 6px; overflow-wrap: anywhere; }
.file-footer { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 8px 16px; }
.file-detail, .operation-form { display: grid; justify-items: start; gap: 12px; min-width: 0; overflow-wrap: anywhere; }
.file-detail h2 { font-size: 18px; max-width: 100%; }
.file-detail dl { display: grid; grid-template-columns: auto minmax(0, 1fr); gap: 6px 18px; width: 100%; margin: 0; }
.file-detail dt { color: var(--color-muted); }
.file-detail dd { margin: 0; }
.preview-image { max-width: 100%; max-height: 46dvh; object-fit: contain; border-radius: 6px; }
.operation-buttons { justify-self: end; }
.operation-error { color: var(--el-color-danger); }
@media (max-width: 500px) {
  .file-toolbar { padding: 12px; }
  .file-search { flex: 1 1 100%; max-width: none; }
  .file-management :deep(.el-button) { padding-inline: 8px; }
}
</style>
