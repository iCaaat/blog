<script setup>
import { Download, Upload } from '@lucide/vue'
import { ElButton, ElProgress } from 'element-plus'
import 'element-plus/es/components/progress/style/css'
import { ref, watch } from 'vue'
import FolderPicker from '../files/FolderPicker.vue'
import { adminFilesApi } from '../files/adminFilesApi.js'

const props = defineProps({ mode: { type: String, required: true } })
const busy = defineModel('busy', { type: Boolean, default: false })
const emit = defineEmits(['pick', 'cancel', 'error'])
const folderId = ref(null)
const folderReady = ref(false)
const browserFiles = ref([])
const page = ref(1)
const pages = ref(0)
const reload = ref(0)
const listing = ref(false)
const listError = ref('')
const uploadError = ref('')
const progress = ref(0)
const selected = ref(null)
const input = ref(null)

watch(folderId, () => { page.value = 1 }, { flush: 'sync' })

watch([folderId, folderReady, page, reload], async ([id, ready, currentPage], _, onCleanup) => {
  if (props.mode !== 'choose' || !ready) return
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  listing.value = true
  listError.value = ''
  try {
    const result = await adminFilesApi.list({ folderId: id, page: currentPage }, controller.signal)
    if (controller.signal.aborted) return
    browserFiles.value = result.records
    pages.value = result.pages
  } catch (error) {
    if (controller.signal.aborted) return
    listError.value = error.message || '读取文件失败'
    emit('error', error)
  } finally {
    if (!controller.signal.aborted) listing.value = false
  }
})

function selectFile(event) {
  selected.value = event.target.files[0] ?? null
  event.target.value = ''
  uploadError.value = ''
}

async function upload() {
  if (!selected.value || !folderReady.value || busy.value) return
  busy.value = true
  progress.value = 0
  uploadError.value = ''
  try {
    const stored = await adminFilesApi.upload(selected.value, folderId.value, (percent) => {
      progress.value = percent
    }, 'SOFTWARE')
    emit('pick', stored)
  } catch (error) {
    uploadError.value = error.message || '上传失败，请重试'
    emit('error', error)
  } finally {
    busy.value = false
  }
}

const canAssociate = (file) => ['SOFTWARE', 'GENERAL'].includes(file.purpose)
</script>

<template>
  <div class="installer-picker">
    <FolderPicker v-model="folderId" :disabled="busy" @ready="folderReady = $event" @error="emit('error', $event)" />

    <template v-if="mode === 'upload'">
      <p>上传后，文件会留在所选目录中，并默认保持私有。</p>
      <div class="picker-actions">
        <ElButton size="small" :disabled="busy" @click="input.click()">选择本地文件</ElButton>
        <input ref="input" type="file" hidden @change="selectFile" />
        <span v-if="selected">{{ selected.name }}</span>
      </div>
      <div v-if="busy" role="status">
        <p>{{ progress === 100 ? '服务器正在保存…' : '正在上传安装包…' }}</p>
        <ElProgress :percentage="progress ?? 0" :indeterminate="progress === null" :show-text="progress !== null" />
      </div>
      <p v-if="uploadError" role="alert">{{ uploadError }}</p>
      <div class="picker-actions">
        <ElButton size="small" type="primary" :disabled="!folderReady || !selected" :loading="busy" @click="upload">
          <Upload :size="14" aria-hidden="true" /> 上传并关联
        </ElButton>
        <ElButton size="small" :disabled="busy" @click="emit('cancel')">关闭上传</ElButton>
      </div>
    </template>

    <template v-else>
      <p v-if="folderReady && listing" role="status">正在读取文件…</p>
      <div v-else-if="folderReady && listError">
        <p role="alert">{{ listError }}</p>
        <ElButton size="small" @click="reload += 1">重试文件列表</ElButton>
      </div>
      <ul v-else-if="folderReady && browserFiles.length" class="installer-list" aria-label="当前目录的文件">
        <li v-for="file in browserFiles" :key="file.id">
          <span>{{ file.name }}</span>
          <ElButton size="small" :disabled="!canAssociate(file)" :aria-label="'关联 ' + file.name" @click="emit('pick', file)">
            <Download :size="14" aria-hidden="true" /> {{ canAssociate(file) ? '关联' : '不可用' }}
          </ElButton>
        </li>
      </ul>
      <p v-else-if="folderReady">当前目录没有文件。</p>
      <div class="picker-actions">
        <ElButton size="small" @click="emit('cancel')">关闭文件选择</ElButton>
        <template v-if="folderReady && !listing && !listError && pages > 1">
          <ElButton size="small" :disabled="page <= 1" @click="page -= 1">上一页</ElButton>
          <span>{{ page }} / {{ pages }}</span>
          <ElButton size="small" :disabled="page >= pages" @click="page += 1">下一页</ElButton>
        </template>
      </div>
    </template>
  </div>
</template>

<style scoped>
.installer-picker { display: grid; gap: 10px; padding: 12px; border: 1px solid var(--color-border); border-radius: 6px; }
.installer-picker p { color: var(--color-muted); font-size: 13px; }
.installer-picker [role="alert"] { color: var(--el-color-danger); }
.installer-list { display: grid; max-height: 230px; overflow: auto; gap: 4px; list-style: none; margin: 0; padding: 0; }
.installer-list li { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding-block: 4px; border-bottom: 1px solid var(--color-border); }
.picker-actions { display: flex; flex-wrap: wrap; gap: 7px; align-items: center; }
.picker-actions :deep(.el-button) { margin: 0; }
.installer-picker :deep(.el-button span) { gap: 4px; }
</style>
