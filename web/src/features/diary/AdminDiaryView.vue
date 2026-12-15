<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { BookOpen, Feather, LockKeyhole } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { onBeforeRouteLeave, onBeforeRouteUpdate, RouterLink, useRoute, useRouter } from 'vue-router'
import DiaryBodyEditor from './DiaryBodyEditor.vue'
import { changePublication, listDiaries, readDiary, saveDiary } from './diaryApi.js'

const route = useRoute()
const router = useRouter()
const today = new Intl.DateTimeFormat('sv-SE').format(new Date())
const date = computed(() => /^\d{4}-\d{2}-\d{2}$/.test(route.query.date) ? route.query.date : today)
const records = ref([])
const saved = ref(null)
const title = ref('')
const body = ref('')
const loading = ref(true)
const pending = ref(false)
const attachmentBusy = ref(false)
const busy = computed(() => pending.value || attachmentBusy.value)
const failure = ref('')
const feedback = ref('')
const loadFailed = ref(false)
const reload = ref(0)
const published = computed(() => saved.value?.status === 'published')
const dirty = computed(() => title.value !== (saved.value?.title ?? '') || body.value !== (saved.value?.body ?? ''))
const valid = computed(() => title.value.trim() && body.value.trim())
const reader = computed(() => ({ name: 'diary', query: published.value ? { date: date.value } : {} }))
const editor = day => ({ name: 'admin-diary', query: { date: day } })

function populate(entry) {
  saved.value = entry
  title.value = entry?.title ?? ''
  body.value = entry?.body ?? ''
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
  populate(null)
  try {
    const list = await listDiaries(controller.signal)
    if (controller.signal.aborted) return
    records.value = list
    if (list.some(item => item.date === day)) {
      const entry = await readDiary(day, controller.signal)
      if (!controller.signal.aborted) populate(entry)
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

async function submit(action) {
  if (loading.value || busy.value || loadFailed.value) return
  if (action === 'save' && (!valid.value || published.value || !dirty.value)) return
  if (action !== 'save' && (dirty.value || !saved.value)) return
  pending.value = true
  failure.value = feedback.value = ''
  try {
    const entry = action === 'save'
      ? await saveDiary(date.value, { title: title.value, body: body.value, revision: saved.value?.revision ?? 0 })
      : await changePublication(saved.value, action === 'publish')
    populate(entry)
    const { date: day, title: name, status } = entry
    records.value = [{ date: day, title: name, status }, ...records.value.filter(item => item.date !== day)]
      .sort((a, b) => b.date.localeCompare(a.date))
    feedback.value = { save: '已保存，仅管理员可见。', publish: '已发布，访客可以阅读。', withdraw: '已撤回，仅管理员可见。' }[action]
  } catch (error) {
    failure.value = describe(error)
  } finally {
    pending.value = false
  }
}

function canLeave() {
  if (busy.value) return false
  return !dirty.value || window.confirm('还有未保存的文字，确定放弃修改并离开吗？')
}
onBeforeRouteLeave(canLeave)
onBeforeRouteUpdate(canLeave)
function beforeUnload(event) {
  if (!dirty.value && !busy.value) return
  event.preventDefault()
  event.returnValue = true
}
onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onUnmounted(() => window.removeEventListener('beforeunload', beforeUnload))
</script>

<template>
  <header class="heading">
    <h1><Feather :size="25" aria-hidden="true" />写日记</h1>
    <RouterLink :to="reader" class="text-link"><BookOpen :size="16" />{{ published ? '阅读这篇' : '林间手记' }}</RouterLink>
  </header>
  <p v-if="loading" role="status">正在打开日记…</p>
  <div v-else-if="loadFailed" role="alert">
    {{ failure }} <ElButton @click="reload++">重试</ElButton>
  </div>
  <div v-else class="workspace">
    <form class="editor" @submit.prevent="submit('save')">
      <div class="metadata">
        <input type="date" aria-label="日记日期" min="1000-01-01" max="9999-12-31"
          :value="date" :disabled="busy" @change="chooseDay" />
        <span v-if="published">已公开</span>
        <span v-else><LockKeyhole :size="14" />{{ saved ? '私密草稿' : '仅管理员可见' }}</span>
      </div>
      <ElInput v-model="title" aria-label="标题" placeholder="给今天起个标题" maxlength="120"
        class="title" :readonly="published || pending" />
      <DiaryBodyEditor :key="date" v-model="body" :published="published" :pending="pending" @busy="attachmentBusy = $event" />
      <div class="feedback">
        <p v-if="failure" role="alert">{{ failure }}</p>
        <p v-else role="status">{{ dirty ? '有未保存的修改' : feedback || (published ? '撤回后可以继续编辑。' : '先保存为草稿，再选择是否公开。') }}</p>
        <span aria-label="正文字段已用字符">{{ body.length }} / 50000</span>
      </div>
      <div class="actions">
        <ElButton v-if="published" :disabled="busy" @click="submit('withdraw')">撤回为草稿</ElButton>
        <template v-else>
          <ElButton native-type="submit" type="primary" :disabled="busy || !valid || !dirty">保存草稿</ElButton>
          <ElButton :disabled="busy || !saved || dirty" @click="submit('publish')">公开发布</ElButton>
        </template>
      </div>
    </form>
    <nav aria-label="已保存的日记">
      <h2>我的日记</h2>
      <RouterLink v-if="date !== today" :to="editor(today)" class="today">回到今天</RouterLink>
      <p v-if="!records.length">还没有保存的日记。</p>
      <RouterLink v-for="item in records" :key="item.date" :to="editor(item.date)"
        :aria-current="item.date === date ? 'page' : 'false'" class="record">
        <span><time :datetime="item.date">{{ item.date }}</time>{{ item.status === 'published' ? '已公开' : '草稿' }}</span>
        <strong>{{ item.title }}</strong>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped>
.heading, h1, .metadata, .metadata span, .feedback, .record span { display: flex; align-items: center; gap: 8px; }
.heading, .metadata, .feedback, .record span { justify-content: space-between; }
.heading { margin-bottom: 24px; }
h1 { font-size: 27px; }
h1 svg, .today { color: var(--color-accent); }
.workspace { display: grid; grid-template-columns: minmax(0, 1fr) minmax(186px, 25%); gap: 24px; }
.editor {
  min-width: 0;
  display: grid;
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
.title :deep(input) { height: 48px; font: 700 21px var(--font-heading); }
.editor :deep(.el-textarea__inner) { font: 17px/1.95 var(--font-ui); padding: 14px; }
.feedback span { white-space: nowrap; }
[role="alert"] { color: var(--el-color-danger); }
nav { min-width: 0; max-height: 70vh; overflow: auto; }
h2 { font-size: 18px; margin-block: 4px 14px; }
.today { display: inline-block; margin-bottom: 12px; font-size: 14px; }
.record { display: grid; gap: 4px; padding: 12px; border-radius: 6px; }
.record:hover, .record[aria-current="page"] { background: var(--color-accent-soft); }
.record strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 15px; }
@media (max-width: 960px) {
  .workspace { grid-template-columns: minmax(0, 1fr); }
  .heading { margin-bottom: 15px; }
  h1 { font-size: 23px; }
}
</style>
