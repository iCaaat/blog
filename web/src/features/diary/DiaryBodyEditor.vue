<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import { Eye, ImagePlus, Pencil, Smile } from '@lucide/vue'
import { ElButton, ElInput, ElPopover } from 'element-plus'
import { adminFilesApi } from '../files/adminFilesApi.js'
import { useImagePreview } from '../files/useImagePreview.js'
import DiaryBody from './DiaryBody.vue'
import { COMPRESS_PRESETS, compressDiaryImage, formatBytes } from './diaryImageCompress.js'
import { PHOTO_STYLES, diaryImageIds, diaryMediaReference } from './diaryMedia.js'
import { readingEntry } from './diaryReader.js'

const props = defineProps({ published: Boolean, pending: Boolean })
const body = defineModel({ type: String, required: true })
const emit = defineEmits(['busy'])
const COMPRESS_KEY = 'blog.diary.imageCompress'
const STYLE_KEY = 'blog.diary.photoStyle'

function readPref(key, fallback, allowed) {
  try {
    const val = localStorage.getItem(key)
    if (val && allowed.includes(val)) return val
  } catch {}
  return fallback
}

function savePref(key, value) {
  try { localStorage.setItem(key, value) } catch {}
}

const editor = ref(null)
const picker = ref(null)
const preview = ref(props.published)
const expressions = ref(false)
const candidate = ref(null)
const previewUrl = ref('')
const prepared = ref(null)
const compressing = ref(false)
const compressPreset = ref(readPref(COMPRESS_KEY, 'standard', COMPRESS_PRESETS.map(item => item.id)))
const photoStyle = ref(readPref(STYLE_KEY, 'tape', PHOTO_STYLES.map(item => item.id)))
const caption = ref('')
const kind = ref('photo')
const uploading = ref(false)
const problem = ref('')
const locked = computed(() => props.pending || props.published || !!candidate.value)
const isGif = computed(() => candidate.value?.type === 'image/gif')
const paragraphs = computed(() => readingEntry({ body: body.value }).paragraphs)
const { loading, failed, resolve, retry } = useImagePreview(() => diaryImageIds(preview.value || props.published ? body.value : ''))
const emoji = ['😊', '😂', '🥰', '🥹', '😴', '😮', '🎉', '❤️', '👍', '🌧️', '☀️', '🌿']
const compressSummary = computed(() => {
  if (!candidate.value) return ''
  if (compressing.value) return '正在处理图片…'
  const info = prepared.value
  if (!info) return `原图 ${formatBytes(candidate.value.size)}`
  const origDim = info.originalWidth && info.originalHeight ? ` (${info.originalWidth}×${info.originalHeight})` : ''
  if (info.reason === 'gif') return `GIF 动图保持原文件：${formatBytes(info.originalSize)}${origDim}`
  if (info.reason === 'original') return `原图上传：${formatBytes(info.originalSize)}${origDim}`
  if (!info.compressed) return `已保留原图（压缩未更小）：${formatBytes(info.originalSize)}${origDim}`
  const newDim = info.width && info.height ? ` (${info.width}×${info.height})` : ''
  const ratio = info.originalSize > 0 ? Math.max(1, Math.round((1 - info.size / info.originalSize) * 100)) : 0
  return `原图 ${formatBytes(info.originalSize)}${origDim} → ${formatBytes(info.size)}${newDim}（约省 ${ratio}%）`
})

let selection = [0, 0]
let prepareSeq = 0

function revokePreview() {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
    previewUrl.value = ''
  }
}

onBeforeUnmount(revokePreview)

function rememberSelection() {
  const field = editor.value.textarea
  selection = [field.selectionStart, field.selectionEnd]
}

async function prepareCandidate(file, presetId) {
  const seq = ++prepareSeq
  compressing.value = true
  problem.value = ''
  try {
    const result = await compressDiaryImage(file, presetId)
    if (seq === prepareSeq) prepared.value = result
  } catch {
    if (seq === prepareSeq) {
      prepared.value = null
      problem.value = '本地压缩失败，将尝试直接上传原图。'
    }
  } finally {
    if (seq === prepareSeq) compressing.value = false
  }
}

function choosePreset(presetId) {
  if (uploading.value || presetId === compressPreset.value) return
  compressPreset.value = presetId
  savePref(COMPRESS_KEY, presetId)
  if (candidate.value) prepareCandidate(candidate.value, presetId)
}

function chooseStyle(styleId) {
  if (uploading.value || styleId === photoStyle.value) return
  photoStyle.value = styleId
  savePref(STYLE_KEY, styleId)
}

function chooseFile(type) {
  if (locked.value) return
  rememberSelection()
  kind.value = type
  expressions.value = false
  picker.value.click()
}

function selectFile(file) {
  if (!file || locked.value) return
  revokePreview()
  candidate.value = file
  previewUrl.value = URL.createObjectURL(file)
  prepared.value = null
  caption.value = problem.value = ''
  emit('busy', true)
  prepareCandidate(file, compressPreset.value)
}

function paste(event) {
  const file = Array.from(event.clipboardData?.files || []).find(item => item.type.startsWith('image/'))
  if (!file || locked.value) return
  event.preventDefault()
  rememberSelection()
  kind.value = 'photo'
  selectFile(file)
}

function cancelFile() {
  prepareSeq++
  revokePreview()
  candidate.value = null
  prepared.value = null
  compressing.value = false
  problem.value = ''
  emit('busy', false)
}

function replacement(text) {
  const [start, end] = selection
  return body.value.slice(0, start) + text + body.value.slice(end)
}

async function insert(text) {
  body.value = replacement(text)
  await nextTick()
  const field = editor.value?.textarea
  field?.focus()
  field?.setSelectionRange(selection[0] + text.length, selection[0] + text.length)
}

function addEmoji(symbol) {
  if (locked.value) return
  rememberSelection()
  expressions.value = false
  problem.value = ''
  if (replacement(symbol).length > 50000) {
    problem.value = '正文已达到长度上限。'
    return
  }
  insert(symbol)
}

async function upload() {
  if (!candidate.value || uploading.value || compressing.value) return
  problem.value = ''
  const label = caption.value.trim()
  const photo = kind.value === 'photo'
  const [start, end] = selection
  const leadingBreaks = body.value.slice(0, start).match(/\n{0,2}$/)[0]
  const trailingBreaks = body.value.slice(end).match(/^\n{0,2}/)[0]
  const before = photo && start > 0 ? '\n\n'.slice(leadingBreaks.length) : ''
  const after = photo ? '\n\n'.slice(trailingBreaks.length) : ''
  const token = id => before + diaryMediaReference(kind.value, id, label, photo ? photoStyle.value : '') + after
  if (replacement(token('0'.repeat(36))).length > 50000) {
    problem.value = '正文长度不足以插入图片，请缩短后重试。'
    return
  }
  uploading.value = true
  try {
    const fileToUpload = prepared.value?.file || candidate.value
    const image = await adminFilesApi.upload(fileToUpload, null, null, 'DIARY_IMAGE')
    await insert(token(image.id))
    cancelFile()
  } catch (error) {
    problem.value = error.status === 415 ? '请选择有效的 PNG、JPEG 或 GIF 图片。'
      : error.status === 413 ? '图片超过上传大小限制（20MB），请切换更小的压缩档位。'
      : error.status === 401 ? '登录已失效，请先保留正文并重新登录。'
      : '上传失败，请重试或重新选择图片。'
  } finally {
    uploading.value = false
  }
}
</script>

<template>
  <div v-show="!published" class="tools" role="group" aria-label="正文工具">
    <template v-if="!published && !preview">
      <ElButton :disabled="locked" @click="chooseFile('photo')"><ImagePlus />插入图片</ElButton>
      <ElPopover v-model:visible="expressions" trigger="click" placement="bottom-start" :width="204">
        <template #reference><ElButton :disabled="locked" :aria-expanded="expressions"><Smile />表情</ElButton></template>
        <div class="emoji-grid" @keydown.esc="expressions = false">
          <button v-for="symbol in emoji" :key="symbol" type="button" @click="addEmoji(symbol)">{{ symbol }}</button>
        </div>
        <ElButton text @click="chooseFile('sticker')">上传表情包</ElButton>
      </ElPopover>
    </template>
    <ElButton v-if="!published" :disabled="locked" :aria-pressed="preview" @click="preview = !preview">
      <component :is="preview ? Pencil : Eye" />{{ preview ? '返回编辑' : '预览' }}
    </ElButton>
    <input ref="picker" type="file" hidden accept="image/png,image/jpeg,image/gif"
      @change="selectFile($event.target.files[0]); $event.target.value = ''" />
  </div>
  <div v-if="candidate" class="attachment">
    <div class="attachment-head">
      <img v-if="previewUrl" class="thumb" :src="previewUrl" :alt="candidate.name" />
      <div class="meta">
        <strong>{{ candidate.name }}</strong>
        <p>{{ compressSummary }}</p>
      </div>
    </div>
    <div v-if="!isGif" class="option-row" role="group" aria-label="图片压缩档位">
      <span class="option-label">压缩方式</span>
      <button v-for="preset in COMPRESS_PRESETS" :key="preset.id" type="button" class="chip"
        :aria-pressed="compressPreset === preset.id" :title="preset.hint" :disabled="uploading"
        @click="choosePreset(preset.id)">{{ preset.label }}</button>
    </div>
    <div v-if="kind === 'photo'" class="option-row" role="group" aria-label="贴图展示样式">
      <span class="option-label">展示样式</span>
      <button v-for="style in PHOTO_STYLES" :key="style.id" type="button" class="chip"
        :aria-pressed="photoStyle === style.id" :disabled="uploading"
        @click="chooseStyle(style.id)">{{ style.label }}</button>
    </div>
    <div class="attachment-actions">
      <ElInput v-model="caption" maxlength="120" aria-label="图片说明" placeholder="图片说明（选填）"
        :disabled="uploading" @keydown.enter.prevent="upload" />
      <ElButton type="primary" :loading="uploading" :disabled="compressing" @click="upload">插入正文</ElButton>
      <ElButton :disabled="uploading" @click="cancelFile">取消</ElButton>
    </div>
  </div>
  <p v-if="problem" class="problem" role="alert">{{ problem }}</p>
  <div v-if="preview || published" class="preview" aria-label="正文预览">
    <p v-if="loading" role="status">正在加载图片…</p>
    <p v-if="failed" role="alert">部分图片加载失败。<ElButton text @click="retry">重试</ElButton></p>
    <DiaryBody v-if="paragraphs.length" :paragraphs="paragraphs" :resolve="resolve" />
    <p v-else>还没有正文。</p>
  </div>
  <ElInput v-show="!preview && !published" ref="editor" v-model="body" type="textarea" aria-label="正文"
    placeholder="今天发生了什么？" maxlength="50000" :autosize="{ minRows: 10, maxRows: 24 }"
    :readonly="locked" @paste="paste" />
</template>

<style scoped>
.tools, .attachment-actions, .option-row { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.tools :deep(.el-button), .attachment-actions :deep(.el-button) { margin: 0; }
.tools svg { width: 16px; height: 16px; margin-right: 5px; }
.attachment {
  display: grid;
  gap: 10px;
  padding: 12px;
  background: color-mix(in srgb, var(--color-accent-soft) 72%, var(--color-surface));
  border: 1px solid var(--color-border);
  border-radius: 8px;
}
.attachment-head { display: flex; align-items: center; gap: 10px; min-width: 0; }
.thumb { width: 56px; height: 56px; border-radius: 6px; object-fit: cover; flex-shrink: 0; border: 1px solid var(--color-border); }
.meta { min-width: 0; display: grid; gap: 2px; font-size: 13px; }
.meta strong { overflow-wrap: anywhere; }
.meta p { color: var(--color-muted); font-size: 12px; font-variant-numeric: tabular-nums; }
.option-label { font-size: 12px; color: var(--color-muted); margin-right: 2px; }
.chip {
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-muted);
  font-size: 12px;
  cursor: pointer;
}
.chip:hover:not(:disabled) { border-color: var(--color-accent); color: var(--color-accent); }
.chip[aria-pressed='true'] {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-weight: 700;
}
.chip:disabled { opacity: .6; cursor: not-allowed; }
.attachment-actions :deep(.el-input) { flex: 1 1 160px; }
.emoji-grid { display: grid; grid-template-columns: repeat(4, 1fr); }
.emoji-grid button { border: 0; background: transparent; cursor: pointer; padding: 5px; font-size: 20px; }
.emoji-grid button:hover { background: var(--color-accent-soft); }
.problem { color: var(--el-color-danger); font-size: 14px; }
.preview {
  --rule: var(--color-border);
  --script: 'STKaiti', 'KaiTi', 'Kaiti SC', var(--font-ui-serif);
  min-height: 160px; padding: 16px; border: 1px solid var(--rule); border-radius: 6px;
  overflow-wrap: anywhere;
}
</style>
