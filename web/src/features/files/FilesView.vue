<script setup>
import { ArrowLeft, ChevronDown, ChevronRight, FileCode, FileText, Folder, FolderOpen, FolderPlus, Image, LayoutGrid, List, Search, Upload, X } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import FileActions from './FileActions.vue'
import FileEntries from './FileEntries.vue'
import { files, folders } from './sampleFiles'

const fileTypes = {
  markdown: { label: 'Markdown', icon: FileCode },
  text: { label: '文本文档', icon: FileText },
  pdf: { label: 'PDF 文档', icon: FileText },
  image: { label: 'JPEG 图片', icon: Image },
}

const route = useRoute()
const router = useRouter()
const search = ref('')
const viewMode = ref('list')
const viewModes = [
  { id: 'list', name: '列表', icon: List },
  { id: 'grid', name: '图标', icon: LayoutGrid },
]
const details = ref(null)
const selectedFile = ref(null)
const currentFolder = computed(() => folders.find((folder) => folder.path === route.query.folder) ?? folders[0])
const currentPath = computed(() => currentFolder.value.path)
const ancestors = computed(() => folders.filter(({ path }) =>
  path === '' || path === currentPath.value || currentPath.value.startsWith(path + '/'),
))
const query = computed(() => search.value.trim().toLowerCase())
const matchesSearch = ({ name }) => name.toLowerCase().includes(query.value)
const parentPath = (path) => path.split('/').slice(0, -1).join('/')
const visibleFolders = computed(() => folders.filter((folder) =>
  folder.path && parentPath(folder.path) === currentPath.value && matchesSearch(folder),
))
const visibleFiles = computed(() => files.filter((file) =>
  file.folder === currentPath.value && matchesSearch(file),
))
const count = computed(() => visibleFolders.value.length + visibleFiles.value.length)

function folderLink(path) {
  return { name: 'files', query: path ? { folder: path } : {} }
}

function openDetails(file) {
  selectedFile.value = file
  details.value.showModal()
}

watch(currentPath, () => {
  search.value = ''
  details.value?.close()
})
</script>

<template>
  <div class="files-page">
    <header class="files-heading">
      <RouterLink class="text-link" :to="{ name: 'hub' }">
        <ArrowLeft :size="16" aria-hidden="true" /> 站点导航
      </RouterLink>
      <h1>个人文件</h1>
      <p>浏览示例文件和文件夹。管理操作仅供预览。</p>
    </header>

    <div class="file-browser">
      <aside class="folder-sidebar">
        <h2 id="folder-heading">文件目录</h2>
        <nav aria-labelledby="folder-heading">
          <RouterLink
            v-for="folder in folders"
            :key="folder.path"
            :to="folderLink(folder.path)"
            custom
            v-slot="{ href, navigate }"
          >
            <a
              :href="href"
              :class="{ 'nested-folder': folder.path.includes('/') }"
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
                <option v-for="folder in folders" :key="folder.path" :value="folder.path">
                  {{ folder.path.includes('/') ? '↳ ' : '' }}{{ folder.name }}
                </option>
              </select>
              <ChevronDown :size="16" aria-hidden="true" />
            </div>
          </div>

          <div class="file-tools">
            <ElInput v-model="search" class="file-search" type="search" aria-label="搜索当前目录" placeholder="搜索当前目录">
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
            <div class="file-management" role="group" aria-label="文件管理预览">
              <ElButton class="management-button" disabled>
                <FolderPlus :size="16" aria-hidden="true" /> 新建文件夹
              </ElButton>
              <ElButton class="management-button upload-button" disabled>
                <Upload :size="16" aria-hidden="true" /> 上传
              </ElButton>
            </div>
          </div>
        </div>

        <FileEntries
          v-if="count"
          :folders="visibleFolders"
          :files="visibleFiles"
          :view-mode="viewMode"
          :folder-link="folderLink"
          :file-types="fileTypes"
          @open="openDetails"
        >
          <template #actions="{ entry, folder }"><FileActions :name="entry.name" :folder="folder" /></template>
        </FileEntries>

        <div v-else class="file-empty">
          <span class="empty-icon"><component :is="query ? Search : FolderOpen" :size="24" aria-hidden="true" /></span>
          <p>{{ query ? '没有匹配的文件' : '这个文件夹是空的' }}</p>
          <button v-if="query" class="text-link" type="button" @click="search = ''">清除搜索</button>
        </div>

        <footer class="file-count" role="status">{{ count }} 项</footer>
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
        <img v-if="selectedFile.src" class="preview-image" :src="selectedFile.src" :alt="selectedFile.alt" />
        <span v-else class="details-icon">
          <component :is="fileTypes[selectedFile.kind].icon" :size="30" aria-hidden="true" />
        </span>
        <h3>{{ selectedFile.name }}</h3>
        <dl class="file-properties">
          <div><dt>类型</dt><dd>{{ fileTypes[selectedFile.kind].label }}</dd></div>
          <div><dt>大小</dt><dd>{{ selectedFile.size }}</dd></div>
          <div><dt>更新时间</dt><dd><time :datetime="selectedFile.modified">{{ selectedFile.modified }}</time></dd></div>
          <div><dt>位置</dt><dd>{{ ancestors.map(({ name }) => name).join(' / ') }}</dd></div>
        </dl>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.files-page { padding-block: clamp(26px, 4vw, 56px) clamp(38px, 7vw, 84px); }
.files-heading { margin-bottom: 24px; }
.files-heading h1 { margin-top: 8px; font-size: clamp(36px, 5vw, 54px); }
.files-heading p { margin-top: 7px; color: var(--color-muted); }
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
}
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
.breadcrumbs li > span { font-weight: 750; font-size: 15px; }
.breadcrumbs svg { color: var(--color-muted); }
.folder-select { display: none; }
.file-tools, .file-management, .view-switch { display: flex; align-items: center; }
.file-tools { flex-wrap: wrap; gap: 8px; }
.file-toolbar .file-search { flex: 0 1 196px; width: 196px; }
.file-management { gap: 6px; }
.file-management .management-button {
  min-height: 36px;
  margin: 0;
  padding-inline: 9px;
  font-family: var(--font-ui);
  --el-button-disabled-bg-color: var(--color-surface);
  --el-button-disabled-border-color: var(--color-border);
  --el-button-disabled-text-color: var(--color-muted);
}
.management-button :deep(span) { gap: 5px; }
.file-management .upload-button { --el-button-disabled-bg-color: var(--color-accent-soft); }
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
.file-empty button { padding: 0; border: 0; background: none; cursor: pointer; }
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
.preview-image {
  max-height: 42dvh;
  border-radius: var(--radius-card);
  background: var(--color-bg);
  object-fit: contain;
}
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
