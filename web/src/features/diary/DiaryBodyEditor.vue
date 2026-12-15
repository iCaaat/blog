<script setup>
import { computed, nextTick, ref } from 'vue'
import { Eye, ImagePlus, Pencil, Smile } from '@lucide/vue'
import { ElButton, ElInput, ElPopover } from 'element-plus'
import { adminFilesApi } from '../files/adminFilesApi.js'
import { useImagePreview } from '../files/useImagePreview.js'
import DiaryBody from './DiaryBody.vue'
import { diaryImageIds, diaryMediaReference } from './diaryMedia.js'
import { readingEntry } from './diaryReader.js'

const props = defineProps({ published: Boolean, pending: Boolean })
const body = defineModel({ type: String, required: true })
const emit = defineEmits(['busy'])
const editor = ref(null)
const picker = ref(null)
const preview = ref(props.published)
const expressions = ref(false)
const candidate = ref(null)
const caption = ref('')
const kind = ref('photo')
const uploading = ref(false)
const problem = ref('')
const locked = computed(() => props.pending || props.published || !!candidate.value)
const paragraphs = computed(() => readingEntry({ body: body.value }).paragraphs)
const { loading, failed, resolve, retry } = useImagePreview(() => diaryImageIds(preview.value || props.published ? body.value : ''))
const emoji = ['😊', '😂', '🥰', '🥹', '😴', '😮', '🎉', '❤️', '👍', '🌧️', '☀️', '🌿']
let selection = [0, 0]

function rememberSelection() {
  const field = editor.value.textarea
  selection = [field.selectionStart, field.selectionEnd]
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
  candidate.value = file
  caption.value = problem.value = ''
  emit('busy', true)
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
  candidate.value = null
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
  if (!candidate.value || uploading.value) return
  problem.value = ''
  const label = caption.value.trim()
  const photo = kind.value === 'photo'
  const [start, end] = selection
  const leadingBreaks = body.value.slice(0, start).match(/\n{0,2}$/)[0]
  const trailingBreaks = body.value.slice(end).match(/^\n{0,2}/)[0]
  const before = photo && start > 0 ? '\n\n'.slice(leadingBreaks.length) : ''
  const after = photo ? '\n\n'.slice(trailingBreaks.length) : ''
  const token = id => before + diaryMediaReference(kind.value, id, label) + after
  if (replacement(token('0'.repeat(36))).length > 50000) {
    problem.value = '正文长度不足以插入图片，请缩短后重试。'
    return
  }
  uploading.value = true
  try {
    const image = await adminFilesApi.upload(candidate.value, null, null, 'DIARY_IMAGE')
    await insert(token(image.id))
    cancelFile()
  } catch (error) {
    problem.value = error.status === 415 ? '请选择有效的 PNG、JPEG 或 GIF 图片。'
      : error.status === 413 ? '图片超过上传大小限制，请选择较小的图片。'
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
    <span>{{ candidate.name }}</span>
    <ElInput v-model="caption" maxlength="120" aria-label="图片说明" placeholder="图片说明（选填）" :disabled="uploading" @keydown.enter.prevent="upload" />
    <ElButton type="primary" :loading="uploading" @click="upload">插入正文</ElButton>
    <ElButton :disabled="uploading" @click="cancelFile">取消</ElButton>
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
.tools, .attachment { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.tools :deep(.el-button), .attachment :deep(.el-button) { margin: 0; }
.tools svg { width: 16px; height: 16px; margin-right: 5px; }
.attachment { padding: 10px; background: var(--color-accent-soft); border-radius: 6px; }
.attachment span { overflow-wrap: anywhere; }
.attachment :deep(.el-input) { flex: 1 1 150px; }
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
