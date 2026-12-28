<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { BookOpen, Feather, LockKeyhole, Plus, Trash2 } from '@lucide/vue'
import { ElButton, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import { onBeforeRouteLeave, onBeforeRouteUpdate, RouterLink, useRoute, useRouter } from 'vue-router'
import DiaryBodyEditor from './DiaryBodyEditor.vue'
import DiaryWeather from './DiaryWeather.vue'
import { changePublication, deleteDraft, listDiaries, readDiary, saveDiary, saveNote, withdrawNote } from './diaryApi.js'
import { diaryExcerpt } from './diaryMedia.js'

const route = useRoute()
const router = useRouter()
const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' }).format(new Date())
const date = computed(() => /^\d{4}-\d{2}-\d{2}$/.test(route.query.date) ? route.query.date : today)
const records = ref([])
const saved = ref(null)
const title = ref('')
const body = ref('')
const noteTime = ref('')
const timeEdited = ref(false)
const loading = ref(true)
const pending = ref(false)
const attachmentBusy = ref(false)
const weatherBusy = ref(false)
const queuedWeather = ref(null)
const busy = computed(() => pending.value || attachmentBusy.value || weatherBusy.value)
const failure = ref('')
const feedback = ref('')
const loadFailed = ref(false)
const reload = ref(0)
const selected = ref(null)
const editorHeading = ref(null)
const legacy = computed(() => selected.value === 'legacy')
const current = computed(() => legacy.value ? saved.value : saved.value?.notes.find(note => note.id === selected.value))
const published = computed(() => current.value?.status === 'published')
const validTime = computed(() => legacy.value || /^\d{2}:\d{2}$/.test(noteTime.value))
const dirtyTime = computed(() => !legacy.value && (current.value ? noteTime.value !== current.value.time : timeEdited.value))
const dirtyTitle = computed(() => title.value !== (saved.value?.title ?? ''))
const dirty = computed(() => !!selected.value && (dirtyTitle.value || dirtyTime.value || body.value !== (current.value?.body ?? '')))
const valid = computed(() => Boolean(body.value.trim()) && validTime.value && (!legacy.value || Boolean(title.value.trim())))
const items = computed(() => {
  const day = saved.value
  if (!day) return []
  const previous = day.body ? [{ id: 'legacy', time: '原日记', body: day.body, status: day.status, revision: day.revision }] : []
  return [...previous, ...day.notes].map(item => ({ ...item, excerpt: diaryExcerpt(item.body) }))
})
const hasPublic = computed(() => items.value.some(item => item.status === 'published'))
const reader = computed(() => ({ name: 'diary', query: hasPublic.value ? { date: date.value } : {} }))
const editor = day => ({ name: 'admin-diary', query: { date: day } })
const statusLabel = { published: '已公开', draft: '草稿', mixed: '部分公开' }

function currentShanghaiTime() {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Shanghai',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date())
  const hour = parts.find(part => part.type === 'hour')?.value ?? '00'
  const minute = parts.find(part => part.type === 'minute')?.value ?? '00'
  return `${hour}:${minute}`
}

function onTimeInput(event) {
  noteTime.value = event.target.value
  timeEdited.value = true
}

function select(id) {
  selected.value = id
  title.value = saved.value?.title ?? ''
  body.value = current.value?.body ?? ''
  timeEdited.value = false
  noteTime.value = id && id !== 'legacy' ? (current.value?.time ?? currentShanghaiTime()) : ''
}

async function openEditor(id) {
  if (busy.value || id === selected.value || !canLeave()) return
  failure.value = feedback.value = ''
  select(id)
  if (id) {
    await nextTick()
    editorHeading.value?.focus()
  }
}

function addNote() {
  const id = Array.from(crypto.getRandomValues(new Uint8Array(16)), byte => byte.toString(16).padStart(2, '0')).join('')
  openEditor(id)
}

function describe(error) {
  if (error.status === 401) return '登录已失效，请复制未保存的内容后重新登录。'
  if (error.status === 403) return '只有管理员可以写日记。'
  if (error.status === 409) return '该日记已有更新，请先复制未保存的文字，再刷新页面。'
  if (error.status === 422) return '正文中的图片已不可用，请移除引用或重新上传。'
  if (error.status === 400) return '请检查日期、标题和正文。'
  return '无法连接日记服务，请稍后重试。'
}

watch([date, reload], async ([day], _, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  loadFailed.value = false
  failure.value = feedback.value = ''
  saved.value = null
  queuedWeather.value = null
  select(null)
  try {
    const list = await listDiaries(controller.signal)
    if (controller.signal.aborted) return
    records.value = list
    if (list.some(item => item.date === day)) {
      const entry = await readDiary(day, controller.signal)
      if (!controller.signal.aborted) saved.value = entry
    }
  } catch (error) {
    if (!controller.signal.aborted) {
      failure.value = describe(error)
      loadFailed.value = true
    }
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

async function chooseDay(event) {
  const field = event.target
  const next = field.value
  if (next && field.validity.valid && next !== date.value) await router.push(editor(next))
  field.value = date.value
}

function updateDay(entry, selection) {
  saved.value = entry
  select(selection)
  records.value = records.value.filter(item => item.date !== date.value)
  if (entry) {
    const status = hasPublic.value ? (items.value.some(item => item.status === 'draft') ? 'mixed' : 'published') : 'draft'
    records.value.push({ date: entry.date, title: entry.title, status })
    records.value.sort((a, b) => b.date.localeCompare(a.date))
  }
}

async function removeDraft(item) {
  if (busy.value || dirty.value || item.status !== 'draft') return
  pending.value = true
  try {
    const text = Array.from(item.excerpt.replace(/\s+/g, ' '))
    const excerpt = text.length > 32 ? text.slice(0, 32).join('') + '…' : text.join('')
    const effect = items.value.length === 1 ? '当天将从「我的日记」移除。'
      : item.id === 'legacy' ? '原日记标题会一并删除，当天短记会保留。' : '当天其他记录会保留。'
    await ElMessageBox.confirm(`确定永久删除「${excerpt}」吗？${effect}图片文件会保留。`,
      `删除 ${date.value} ${item.time}`, {
        confirmButtonText: '确认删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger',
        type: 'warning',
      })
    const entry = await deleteDraft(date.value, item)
    updateDay(entry, selected.value === item.id ? null : selected.value)
    failure.value = feedback.value = ''
    ElMessage.success('已删除这条记录')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(describe(error))
  } finally {
    pending.value = false
  }
}

async function submit(action) {
  if (loading.value || busy.value || loadFailed.value) return
  if (!selected.value || (action !== 'withdraw' && (!valid.value || published.value))) return
  if (action === 'save' && !dirty.value) return
  if (action === 'publish' && legacy.value && dirty.value) return
  pending.value = true
  failure.value = feedback.value = ''
  try {
    let entry
    if (legacy.value) {
      entry = action === 'save'
        ? await saveDiary(date.value, { title: title.value, body: body.value, revision: saved.value.revision })
        : await changePublication(saved.value, action === 'publish')
    } else if (action === 'withdraw') {
      entry = await withdrawNote(date.value, current.value)
    } else {
      const draft = { body: body.value, revision: current.value?.revision ?? 0, publish: action === 'publish' }
      if (dirtyTime.value && validTime.value) draft.time = noteTime.value
      if (!saved.value && queuedWeather.value) draft.weather = queuedWeather.value
      if (dirtyTitle.value) Object.assign(draft, { title: title.value, titleRevision: saved.value?.revision ?? 0 })
      entry = await saveNote(date.value, selected.value, draft)
      queuedWeather.value = null
    }
    updateDay(entry, selected.value)
    feedback.value = { save: '草稿已保存。', publish: '已发布，访客可以阅读。', withdraw: '已撤回为草稿。' }[action]
  } catch (error) {
    failure.value = describe(error)
  } finally {
    pending.value = false
  }
}

function canLeave(changingDay = false) {
  if (busy.value) return false
  const discard = dirty.value || (changingDay && queuedWeather.value)
  return !discard || window.confirm('还有未保存的修改，确定放弃并离开吗？')
}
onBeforeRouteLeave(() => canLeave(true))
onBeforeRouteUpdate(() => canLeave(true))
function beforeUnload(event) {
  if (!dirty.value && !busy.value && !queuedWeather.value) return
  event.preventDefault()
  event.returnValue = true
}
onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onUnmounted(() => window.removeEventListener('beforeunload', beforeUnload))
</script>

<template>
  <header class="heading">
    <h1><Feather :size="25" aria-hidden="true" />写日记</h1>
    <RouterLink :to="reader" class="text-link"><BookOpen :size="16" />{{ hasPublic ? '阅读这篇' : '林间手记' }}</RouterLink>
  </header>
  <p v-if="loading" role="status">正在打开日记…</p>
  <div v-else-if="loadFailed" role="alert">
    {{ failure }} <ElButton @click="reload++">重试</ElButton>
  </div>
  <div v-else class="workspace">
    <section class="editor" aria-label="当日日记">
      <div class="metadata">
        <input type="date" aria-label="日记日期" min="1000-01-01" max="9999-12-31"
          :value="date" :disabled="busy" @change="chooseDay" />
        <ElButton type="primary" :disabled="busy" @click="addNote"><Plus :size="16" />记一条</ElButton>
      </div>
      <DiaryWeather :key="date" v-model:queued="queuedWeather" :date="date" :today="today"
        :day="saved" :disabled="busy" @busy="weatherBusy = $event" @saved="saved.weather = $event" />
      <h2 v-if="saved?.title">{{ saved.title }}</h2>
      <form v-if="selected" class="composer" @submit.prevent="submit('save')">
        <div class="compose-heading">
          <div class="compose-title">
            <h3 ref="editorHeading" tabindex="-1">{{ legacy ? '原日记' : current ? current.time + ' 短记' : '新短记' }}</h3>
            <label v-if="!legacy" class="note-time">
              <span>记录时间</span>
              <input type="time" aria-label="记录时间" :value="noteTime" :disabled="published || busy" @input="onTimeInput" />
            </label>
          </div>
          <ElButton text :disabled="busy" @click="openEditor(null)">收起</ElButton>
        </div>
        <ElInput v-if="legacy || !saved?.body" v-model="title" aria-label="当天标题"
          :placeholder="legacy ? '日记标题' : '当天标题（选填，当天公开短记共用）'" maxlength="120"
          :readonly="published || pending" />
        <DiaryBodyEditor :key="date + selected + published" v-model="body" :published="published" :pending="pending" @busy="attachmentBusy = $event" />
        <div class="feedback">
          <p v-if="failure" role="alert">{{ failure }}</p>
          <p v-else role="status">{{ !validTime ? '请选择有效的记录时间。' : dirty ? '有未保存的修改' : feedback || (published ? '已公开，撤回后可以编辑或删除。' : current ? '私密草稿' : timeEdited ? '将按 ' + noteTime + ' 记录。' : '未改时间时，首次保存按当前北京时间记录。') }}</p>
          <span aria-label="正文字段已用字符">{{ body.length }} / 50000</span>
        </div>
        <div class="actions">
          <ElButton v-if="published" :disabled="busy" @click="submit('withdraw')">撤回为草稿</ElButton>
          <template v-else>
            <ElButton native-type="submit" :disabled="busy || !valid || !dirty">存草稿</ElButton>
            <ElButton type="primary" :disabled="busy || !valid || (legacy && dirty)" @click="submit('publish')">
              {{ legacy ? '发布原日记' : '发布这条' }}
            </ElButton>
          </template>
        </div>
      </form>
      <p v-if="!items.length && !selected" class="empty">这一天还没有记录。</p>
      <ul v-if="items.length" class="note-list" aria-label="当天的记录">
        <li v-for="item in items" :key="item.id">
          <button type="button" class="note" :aria-pressed="selected === item.id" :disabled="busy" @click="openEditor(item.id)">
            <strong>{{ item.time }}</strong><span class="excerpt">{{ item.excerpt }}</span>
            <small>{{ statusLabel[item.status] }}</small>
          </button>
          <button type="button" class="remove" :disabled="busy || dirty || item.status !== 'draft'"
            :aria-label="item.status === 'published' ? item.time + ' 撤回后可删除' : '删除 ' + item.time + ' ' + item.excerpt"
            :title="item.status === 'published' ? '请先打开条目并撤回为草稿' : dirty ? '请先保存或放弃当前修改' : '删除这条记录'"
            @click="removeDraft(item)">
            <LockKeyhole v-if="item.status === 'published'" :size="16" aria-hidden="true" />
            <Trash2 v-else :size="16" aria-hidden="true" />
            <span>删除</span>
          </button>
        </li>
      </ul>
    </section>
    <nav aria-label="已保存的日记">
      <h2>我的日记</h2>
      <RouterLink v-if="date !== today" :to="editor(today)" class="today">回到今天</RouterLink>
      <p v-if="!records.length">还没有保存的日记。</p>
      <RouterLink v-for="item in records" :key="item.date" :to="editor(item.date)"
        :aria-current="item.date === date ? 'page' : 'false'" class="record">
        <span><time :datetime="item.date">{{ item.date }}</time>{{ statusLabel[item.status] }}</span>
        <strong>{{ item.title || '当日手记' }}</strong>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped>
.heading, h1, .metadata, .feedback, .record span { display: flex; align-items: center; gap: 8px; }
.heading, .metadata, .feedback, .record span { justify-content: space-between; }
.heading { margin-bottom: 24px; }
h1 { font-size: 27px; }
h1 svg, .today { color: var(--color-accent); }
.workspace { display: grid; grid-template-columns: minmax(0, 1fr) minmax(186px, 25%); gap: 24px; }
.editor, .composer, .record {
  min-width: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr);
}
.editor {
  align-self: start;
  gap: 14px;
  padding: clamp(14px, 2.4vw, 32px);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-top: 3px solid var(--color-accent);
  border-radius: var(--radius-card);
}
.metadata, .feedback, nav p, .record span { font-size: 13px; color: var(--color-muted); }
.metadata { flex-wrap: wrap; }
.metadata input { color: var(--color-accent); background: transparent; border: 0; padding: 6px 0; }
.composer { gap: 12px; padding-block: 12px; border-block: 1px solid var(--color-border); }
.compose-heading, .compose-title, .note-time, .note { display: flex; align-items: center; gap: 10px; }
.compose-heading { justify-content: space-between; flex-wrap: wrap; }
.compose-title { flex-wrap: wrap; min-width: 0; }
.compose-heading h3 { font-size: 17px; }
.note-time { gap: 6px; font-size: 13px; color: var(--color-muted); }
.note-time input {
  color: var(--color-accent);
  background: transparent;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  padding: 3px 6px;
  font: inherit;
  font-variant-numeric: tabular-nums;
}
.note-time input:disabled { opacity: .7; cursor: not-allowed; }
.editor h2 { margin: 0; overflow-wrap: anywhere; }
.note-list { min-width: 0; list-style: none; margin: 0; padding: 0; }
.note-list li { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 6px; }
.note-list li + li { border-top: 1px solid var(--color-border); }
.note-list button { min-width: 0; min-height: 46px; background: transparent; border: 0; border-radius: 6px; padding: 8px; cursor: pointer; }
.note { text-align: left; }
.note:hover, .note[aria-pressed="true"] { background: var(--color-accent-soft); }
.note-list .remove {
  display: inline-flex; align-items: center; justify-content: center; gap: 5px;
  min-width: 44px; color: var(--color-muted); font-size: 13px;
}
.remove:enabled:is(:hover, :focus-visible) { color: var(--el-color-danger); background: var(--el-color-danger-light-9); }
.note-list button:disabled { cursor: not-allowed; }
.remove:disabled { opacity: .6; }
.note-list strong { color: var(--color-accent); font-variant-numeric: tabular-nums; }
.excerpt { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.note-list small, .empty { color: var(--color-muted); }
.feedback { flex-wrap: wrap; }
.metadata :deep(svg) { margin-right: 4px; }
.editor :deep(.el-button--primary) {
  --el-button-text-color: var(--color-on-accent);
  --el-button-hover-text-color: var(--color-on-accent);
  --el-button-active-text-color: var(--color-on-accent);
}
.editor :deep(.el-textarea__inner) { font: 17px/1.95 var(--font-ui); padding: 14px; }
.feedback span { white-space: nowrap; }
[role="alert"] { color: var(--el-color-danger); }
nav { min-width: 0; max-height: 70vh; overflow: auto; }
h2 { font-size: 18px; margin-block: 4px 14px; }
.today { display: inline-block; margin-bottom: 12px; font-size: 14px; }
.record { gap: 4px; padding: 12px; border-radius: 6px; }
.record span { flex-wrap: wrap; }
.record:hover, .record[aria-current="page"] { background: var(--color-accent-soft); }
.record strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 15px; }
@media (max-width: 960px) {
  .workspace { grid-template-columns: minmax(0, 1fr); }
  .heading { margin-bottom: 15px; }
  h1 { font-size: 23px; }
}
@media (max-width: 480px) {
  .note-list li { gap: 2px; }
  .note-list .note { gap: 6px; padding-inline: 4px; font-size: 14px; }
  .remove span { display: none; }
  .metadata :deep(.el-button), .composer :deep(.tools .el-button) { padding-inline: 9px; }
}
</style>
