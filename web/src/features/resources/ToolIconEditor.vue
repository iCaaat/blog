<script setup>
import { ImageDown } from '@lucide/vue'
import { ElButton } from 'element-plus'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { adminFilesApi } from '../files/adminFilesApi.js'
import { adminResources } from './resourcesApi.js'
import ToolIcon from './ToolIcon.vue'

const props = defineProps({
  item: { type: Object, default: null },
  installer: { type: Object, default: null },
  software: Boolean,
  websiteUrl: { type: String, default: '' },
  downloadUrl: { type: String, default: '' },
})
// null preserves the saved icon, an empty string removes it, and a Blob replaces it on save.
const change = defineModel({ default: null })
const busy = defineModel('busy', { type: Boolean, default: false })
const input = ref(null)
const preview = ref('')
const previewError = ref('')
const inputError = ref('')
const pending = ref(false)
const importing = ref('')
let importRequest
const custom = computed(() => Boolean(change.value || (change.value === null && props.item?.hasCustomIcon)))
const installerId = computed(() => props.software && props.installer
  && /\.exe$/i.test(props.installer.name) ? props.installer.id : null)
const automaticId = computed(() => props.installer?.visibility === 'PUBLIC' ? installerId.value : null)
const savedId = computed(() => change.value === null && props.item?.hasCustomIcon ? props.item.id : null)
const websiteUrls = computed(() => {
  const urls = [props.websiteUrl.trim(), props.downloadUrl.trim()].filter(Boolean)
  return [...new Set(urls)]
})

watch([change, savedId, automaticId], async ([selected, saved, automatic], _, onCleanup) => {
  const controller = new AbortController()
  let url
  onCleanup(() => {
    controller.abort()
    if (url) URL.revokeObjectURL(url)
  })
  preview.value = ''
  previewError.value = ''
  pending.value = false
  try {
    let image = selected || null
    if (!image && (saved || automatic)) {
      pending.value = true
      image = saved
        ? await adminResources.icon(saved, controller.signal)
        : await adminFilesApi.icon(automatic, controller.signal)
    }
    if (image && !controller.signal.aborted) {
      url = URL.createObjectURL(image)
      preview.value = url
    }
  } catch (error) {
    if (!controller.signal.aborted && (saved || error.status !== 404)) {
      previewError.value = '图标预览暂不可用。'
    }
  } finally {
    if (!controller.signal.aborted) pending.value = false
  }
}, { immediate: true })

function choose(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file) return
  if (!['image/png', 'image/jpeg'].includes(file.type) || !file.size || file.size > 256 * 1024) {
    inputError.value = '请选择不超过 256 KB 的 PNG 或 JPEG 图片。'
    return
  }
  inputError.value = ''
  change.value = file
}

function remove() {
  inputError.value = ''
  change.value = props.item?.hasCustomIcon ? '' : null
}

async function fetchWebsiteIcon([primary, fallback], signal) {
  try {
    return await adminResources.websiteIcon(primary, signal)
  } catch (error) {
    if (!fallback || signal.aborted || error.status === 401 || error.status === 403) throw error
    return adminResources.websiteIcon(fallback, signal)
  }
}

async function importIcon(source) {
  if (busy.value || (source === 'website' && !websiteUrls.value.length)) return
  const request = new AbortController()
  importRequest = request
  busy.value = true
  importing.value = source
  inputError.value = ''
  try {
    const icon = source === 'website'
      ? await fetchWebsiteIcon(websiteUrls.value, request.signal)
      : await adminFilesApi.icon(installerId.value, request.signal)
    if (!request.signal.aborted) change.value = icon
  } catch (error) {
    if (request.signal.aborted) return
    if (source === 'website') inputError.value = error.message || '获取网站图标失败，请重试。'
    else inputError.value = error.status === 404 ? '这个安装包没有可提取的内嵌图标，或文件已不可用。'
      : '获取安装包图标失败，请重试。'
  } finally {
    if (!request.signal.aborted) {
      importing.value = ''
      busy.value = false
    }
  }
}

onScopeDispose(() => {
  if (!importing.value) return
  importRequest.abort()
  busy.value = false
})
</script>

<template>
  <section class="icon-editor" aria-labelledby="tool-icon-heading">
    <h3 id="tool-icon-heading">卡片图标</h3>
    <div class="icon-controls">
      <ToolIcon :src="preview" :software="software" />
      <div class="icon-options">
        <div class="icon-actions">
          <ElButton size="small" :disabled="busy" @click="input.click()">
            {{ custom ? '更换图标' : '上传图标' }}
          </ElButton>
          <ElButton size="small" :disabled="busy || !installerId" :loading="importing === 'installer'" @click="importIcon('installer')">
            <ImageDown v-if="importing !== 'installer'" :size="14" aria-hidden="true" /> 从安装包获取图标
          </ElButton>
          <ElButton size="small" :disabled="busy || !websiteUrls.length" :loading="importing === 'website'" @click="importIcon('website')">
            <ImageDown v-if="importing !== 'website'" :size="14" aria-hidden="true" /> 从网站获取图标
          </ElButton>
          <ElButton v-if="custom" size="small" :disabled="busy" @click="remove">移除自定义图标</ElButton>
          <input ref="input" type="file" aria-label="选择卡片图标" accept="image/png,image/jpeg" hidden @change="choose" />
        </div>
        <p v-if="pending" role="status">正在读取图标…</p>
        <p v-else-if="previewError" role="status">{{ previewError }}</p>
        <p v-else>{{ custom ? '自定义图标' : preview ? '来自公开安装包' : '使用通用图标' }}</p>
      </div>
    </div>
    <p v-if="inputError" class="icon-form-error" role="alert">{{ inputError }}</p>
  </section>
</template>

<style scoped>
.icon-editor { display: grid; gap: 8px; padding-block: 10px; border-top: 1px solid var(--color-border); }
.icon-controls { display: flex; gap: 10px; align-items: center; }
.icon-options { display: grid; gap: 4px; }
.icon-actions { display: flex; flex-wrap: wrap; gap: 6px; }
.icon-actions :deep(.el-button) { margin: 0; }
.icon-actions :deep(.el-button span) { gap: 4px; }
.icon-editor p { color: var(--color-muted); font-size: 13px; }
.icon-editor .icon-form-error { color: var(--el-color-danger); }
</style>
