<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ArrowDown,
  ArrowUp,
  Bell,
  CalendarDays,
  CalendarRange,
  ChevronDown,
  ChevronRight,
  CircleCheckBig,
  ListTodo,
  LockKeyhole,
  Plus,
  RefreshCw,
  Settings,
  Tags,
  X,
} from '@lucide/vue'
import { ElButton, ElDialog, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import { fetchHolidayYear, hasHolidayYear, isHolidayRepeat, loadHolidayCache, saveHolidayCache } from './holidays.js'
import { alignHolidayTask, expandRecurringTasks, resetRepeat } from './recurrence.js'
import { clearCompletedGroup, removeDone, setChecked } from './taskCompletion.js'
import { removeTaskGroup } from './taskGroups.js'
import { DEFAULT_PLACEMENT, insertTask, normalizePlacement, positionAt } from './taskPlacement.js'
import { sortGroupTasks, sortTaskChildren } from './taskSorting.js'
import { readTodoSnapshot, saveTodoSnapshot, unlockTodo } from './todoApi.js'
import { GROUP_COLORS, fingerprintTodoData, flattenTasks, generateTodoId, normalizeTodoData } from './todoSnapshot.js'
import {
  carryOverFromPreviousWeek,
  countCarryOverCandidates,
  createWeekPlan,
  findWeekGroup,
  getWeekRange,
  loadWeeklyConfig,
  saveWeeklyConfig,
} from './weeklyPlan.js'
import TodoCalendarDialog from './TodoCalendarDialog.vue'
import TodoConflictDialog from './TodoConflictDialog.vue'
import TodoSortMenu from './TodoSortMenu.vue'
import TodoTaskRow from './TodoTaskRow.vue'

const REMINDED_KEY = 'blog.todo.reminded'
const SCHEMA_VERSION = 1

function loadReminded() {
  try {
    const parsed = JSON.parse(localStorage.getItem(REMINDED_KEY) || '{}')
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function saveReminded(map) {
  try { localStorage.setItem(REMINDED_KEY, JSON.stringify(map)) } catch {}
}

const freshTask = (text, groupId = '') => ({
  id: generateTodoId(),
  text,
  done: false,
  collapsed: false,
  children: [],
  reminder: '',
  groupId,
})

const mapTask = (xs, id, fn) => xs.map(t => t.id === id ? fn(t) : { ...t, children: mapTask(t.children, id, fn) })
const deleteTask = (xs, id) => xs.filter(t => t.id !== id).map(t => ({ ...t, children: deleteTask(t.children, id) }))
const insertAfter = (xs, id, next) => xs.flatMap(t => t.id === id ? [t, next] : [{ ...t, children: insertAfter(t.children, id, next) }])
const reorderTasks = (xs, a, b) => {
  const i = xs.findIndex(t => t.id === a)
  const j = xs.findIndex(t => t.id === b)
  if (i >= 0 && j >= 0) {
    const copy = [...xs]
    const [moved] = copy.splice(i, 1)
    copy.splice(j, 0, moved)
    return copy
  }
  return xs.map(t => ({ ...t, children: reorderTasks(t.children, a, b) }))
}

// Auth & sync state
const loading = ref(true)
const locked = ref(false)
const authorized = ref(false)
const passcode = ref('')
const unlocking = ref(false)
const unlockError = ref('')
const loadError = ref('')

const version = ref(0)
const lastSavedAt = ref(null)
const lastSavedFingerprint = ref('')
const saving = ref(false)
const syncStatus = ref('已同步')
const syncFailed = ref(false)
const conflict = ref(null)
const deferredConflict = ref(null)
let lastSyncCheckAt = 0

// Todo state
const tasks = ref([])
const groups = ref([])
const taskPlacement = ref({ ...DEFAULT_PLACEMENT })
const newText = ref('')
const newGroupId = ref('')
const focusId = ref('')
const dragId = ref('')
const completedOpen = ref(true)
const weeklyOpen = ref(false)
const weeklyConfig = ref(loadWeeklyConfig())
const settingsOpen = ref(false)
const groupEditorOpen = ref(false)
const calendarOpen = ref(false)
const groupForm = ref({ id: '', name: '', color: GROUP_COLORS[0] })

// Holidays & reminders
const holidayCache = ref(loadHolidayCache())
const holidayBusy = ref(false)
const holidayMessage = ref('')
const clock = ref(Date.now())
const toast = ref('')
let remindedMap = loadReminded()

let loadAbort
let saveTimer
let tickTimer
let toastTimer

const currentData = computed(() => normalizeTodoData({
  tasks: tasks.value,
  groups: groups.value,
  taskPlacement: taskPlacement.value,
}))
const currentFingerprint = computed(() => fingerprintTodoData(currentData.value))
const dirty = computed(() => authorized.value && currentFingerprint.value !== lastSavedFingerprint.value)
const allFlat = computed(() => flattenTasks(tasks.value))
const totalCount = computed(() => allFlat.value.length)
const doneCount = computed(() => allFlat.value.filter(t => t.done).length)
const donePct = computed(() => totalCount.value > 0 ? Math.round((doneCount.value / totalCount.value) * 100) : 0)
const todayLabel = computed(() => new Date(clock.value).toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', weekday: 'short' }))
const missingHolidayNotice = computed(() => allFlat.value.some(t =>
  isHolidayRepeat(t.repeat) && !t.repeatArchived && t.reminderAt
  && (!hasHolidayYear(holidayCache.value, new Date(t.reminderAt).getFullYear())
    || !hasHolidayYear(holidayCache.value, new Date(clock.value).getFullYear())
    || t.repeatPending),
))

const ungrouped = done => tasks.value.filter(t => t.done === done && !(t.groupId || ''))
const grouped = (done, id) => tasks.value.filter(t => t.done === done && t.groupId === id)

// Weekly plan computed state
const thisWeekRange = computed(() => getWeekRange(new Date(clock.value), 0))
const nextWeekRange = computed(() => getWeekRange(new Date(clock.value), 1))
const thisWeekGroup = computed(() => findWeekGroup(groups.value, thisWeekRange.value))
const nextWeekGroup = computed(() => findWeekGroup(groups.value, nextWeekRange.value))
const carryOverCount = computed(() => countCarryOverCandidates({
  tasks: tasks.value,
  groups: groups.value,
  targetWeekRange: thisWeekRange.value,
  baseDate: new Date(clock.value),
  targetWeekOffset: 0,
}))

watch(weeklyConfig, config => saveWeeklyConfig(config), { deep: true })

function applySnapshot(snapshot) {
  const data = normalizeTodoData(snapshot.data)
  tasks.value = data.tasks
  groups.value = data.groups
  taskPlacement.value = data.taskPlacement
  version.value = snapshot.version
  lastSavedAt.value = snapshot.updatedAt
  lastSavedFingerprint.value = fingerprintTodoData(data)
  syncStatus.value = '已同步'
  syncFailed.value = false
  conflict.value = null
  deferredConflict.value = null
}

function lockTodo(expired = false) {
  clearTimeout(saveTimer)
  authorized.value = false
  locked.value = true
  tasks.value = []
  groups.value = []
  conflict.value = null
  deferredConflict.value = null
  unlockError.value = expired ? '访问已失效，请重新输入口令。' : ''
}

async function refresh() {
  loadAbort?.abort()
  const controller = loadAbort = new AbortController()
  loading.value = true
  loadError.value = ''
  try {
    const snapshot = await readTodoSnapshot(controller.signal)
    if (controller.signal.aborted) return
    authorized.value = true
    locked.value = false
    applySnapshot(snapshot)
    if (!conflict.value && !deferredConflict.value) {
      if (weeklyConfig.value.autoGenerate && !findWeekGroup(groups.value, thisWeekRange.value)) {
        const result = createWeekPlan({
          tasks: tasks.value,
          groups: groups.value,
          weekRange: thisWeekRange.value,
          config: weeklyConfig.value,
          carryOver: weeklyConfig.value.autoCarryOver,
          baseDate: new Date(clock.value),
          weekOffset: 0,
        })
        if (result.created) {
          groups.value = result.groups
          tasks.value = result.tasks
          newGroupId.value = result.group.id
          ElMessage.success(
            result.carriedCount > 0
              ? `已自动生成本周计划 ${result.group.name}，并带入 ${result.carriedCount} 项上周未完成任务`
              : `已自动生成本周计划 ${result.group.name}`,
          )
        }
      } else if (!newGroupId.value && thisWeekGroup.value) {
        newGroupId.value = thisWeekGroup.value.id
      }
    }
  } catch (error) {
    if (controller.signal.aborted) return
    if (error.status === 401) lockTodo(authorized.value)
    else loadError.value = error.message || '待办加载失败，请重试。'
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

async function unlock() {
  if (unlocking.value || !passcode.value.trim()) return
  unlocking.value = true
  unlockError.value = ''
  try {
    await unlockTodo(passcode.value)
    passcode.value = ''
    await refresh()
  } catch (error) {
    unlockError.value = error.status === 401 ? '口令不正确，请重新输入。'
      : error.status === 429 ? '尝试次数过多，请稍后再试。'
        : '验证失败，请稍后重试。'
  } finally {
    unlocking.value = false
  }
}

async function persistNow(overrideBaseVersion = null) {
  if (!authorized.value || saving.value || conflict.value || deferredConflict.value) return
  const payload = currentData.value
  const sentFingerprint = fingerprintTodoData(payload)
  const baseVersion = overrideBaseVersion ?? version.value
  saving.value = true
  syncStatus.value = '保存中…'
  syncFailed.value = false
  try {
    const accepted = await saveTodoSnapshot({
      schemaVersion: SCHEMA_VERSION,
      baseVersion,
      data: payload,
    })
    version.value = accepted.version
    lastSavedAt.value = accepted.updatedAt
    lastSavedFingerprint.value = sentFingerprint
    syncStatus.value = currentFingerprint.value === sentFingerprint ? '已同步' : '有未保存修改'
    if (currentFingerprint.value !== sentFingerprint) scheduleSave()
  } catch (error) {
    if (error.status === 401) {
      lockTodo(true)
      return
    }
    if (error.status === 409) {
      syncStatus.value = '版本冲突'
      syncFailed.value = true
      try {
        const latest = await readTodoSnapshot()
        conflict.value = {
          remote: latest,
          localData: currentData.value,
          localVersion: version.value,
        }
      } catch {
        ElMessage.error('云端版本已变化，请刷新后再试。')
      }
      return
    }
    syncStatus.value = '保存失败'
    syncFailed.value = true
    ElMessage.error(error.message || '保存失败，请稍后重试。')
  } finally {
    saving.value = false
  }
}

async function checkRemoteUpdates(manual = false) {
  if (!authorized.value || saving.value || conflict.value) return
  const now = Date.now()
  if (!manual && now - lastSyncCheckAt < 5000) return
  lastSyncCheckAt = now
  try {
    const latest = await readTodoSnapshot()
    if (!authorized.value || saving.value) return
    if (latest.version > version.value) {
      if (!dirty.value && !deferredConflict.value) {
        applySnapshot(latest)
        ElMessage.info(`已同步云端最新 v${latest.version}`)
      } else {
        clearTimeout(saveTimer)
        syncStatus.value = '版本冲突'
        syncFailed.value = true
        conflict.value = {
          remote: latest,
          localData: currentData.value,
          localVersion: version.value,
        }
      }
    } else if (manual && !dirty.value) {
      ElMessage.success(`已是最新版本 v${version.value}`)
    }
  } catch (error) {
    if (error.status === 401) lockTodo(true)
    else if (manual) ElMessage.error(error.message || '同步检查失败')
  }
}

function scheduleSave() {
  if (!authorized.value || conflict.value || deferredConflict.value) return
  clearTimeout(saveTimer)
  syncStatus.value = '有未保存修改'
  saveTimer = setTimeout(() => { void persistNow() }, 800)
}

watch(currentFingerprint, (next, prev) => {
  if (!authorized.value || !prev || next === lastSavedFingerprint.value) return
  scheduleSave()
})

watch(groups, list => {
  if (newGroupId.value && !list.some(g => g.id === newGroupId.value)) newGroupId.value = ''
})

async function useRemoteVersion() {
  const target = conflict.value || deferredConflict.value
  if (!target) return
  applySnapshot(target.remote)
  ElMessage.success(`已采用云端版本 v${version.value}`)
}

async function overwriteRemoteVersion() {
  const target = conflict.value || deferredConflict.value
  if (!target) return
  const latestVersion = target.remote.version
  conflict.value = null
  deferredConflict.value = null
  await persistNow(latestVersion)
  if (!conflict.value && !syncFailed.value) ElMessage.success(`已保存为版本 v${version.value}`)
}

function deferConflict() {
  if (!conflict.value) return
  deferredConflict.value = conflict.value
  conflict.value = null
  syncStatus.value = '版本冲突（已暂停保存）'
  syncFailed.value = true
}

function reopenConflict() {
  if (!deferredConflict.value) return
  conflict.value = {
    ...deferredConflict.value,
    localData: currentData.value,
    localVersion: version.value,
  }
  deferredConflict.value = null
}

// Task actions
function addTopTask() {
  const value = newText.value.trim()
  if (!value) return
  const groupId = groups.value.some(g => g.id === newGroupId.value) ? newGroupId.value : ''
  tasks.value = insertTask(tasks.value, freshTask(value, groupId), taskPlacement.value.level1)
  newText.value = ''
}

function addSibling(task) {
  const next = freshTask('', task.groupId || '')
  focusId.value = next.id
  tasks.value = insertAfter(tasks.value, task.id, next)
}

function addChild({ id, depth }) {
  const next = freshTask('新子任务')
  focusId.value = next.id
  tasks.value = mapTask(tasks.value, id, t => ({
    ...t,
    collapsed: false,
    children: insertTask(t.children, next, positionAt(taskPlacement.value, depth + 1)),
  }))
}

function setReminder({ task, value }) {
  const parsed = value ? new Date(value) : null
  if (parsed && !Number.isFinite(parsed.getTime())) return
  const at = parsed ? parsed.toISOString() : ''
  tasks.value = mapTask(tasks.value, task.id, item =>
    alignHolidayTask({ ...resetRepeat(item), repeat: item.repeatArchived ? '' : item.repeat, reminder: value, reminderAt: at }, holidayCache.value),
  )
  if (remindedMap[task.id]) {
    delete remindedMap[task.id]
    saveReminded(remindedMap)
  }
}

async function confirmRemove(task) {
  try {
    await ElMessageBox.confirm(`确定删除「${task.text || '未命名任务'}」及其所有子任务吗？`, '删除任务', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  tasks.value = deleteTask(tasks.value, task.id)
}

async function confirmClearAll() {
  try {
    await ElMessageBox.confirm('确定删除全部已完成任务及其子任务吗？', '清理已完成', {
      confirmButtonText: '确定清理', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  tasks.value = removeDone(tasks.value)
}

async function confirmClearGroup(group) {
  try {
    await ElMessageBox.confirm(`确定清空「${group.name}」分组中的全部已完成任务吗？`, '清空已完成分组', {
      confirmButtonText: '确定清空', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  tasks.value = clearCompletedGroup(tasks.value, group.id)
}

// Group actions
function saveGroup() {
  const name = groupForm.value.name.trim()
  if (!name) return
  if (groupForm.value.id) {
    groups.value = groups.value.map(g => g.id === groupForm.value.id ? { ...g, name, color: groupForm.value.color } : g)
  } else {
    groups.value = [...groups.value, { id: generateTodoId(), name, color: groupForm.value.color, collapsed: false }]
  }
  groupForm.value = { id: '', name: '', color: GROUP_COLORS[0] }
}

function moveGroup(id, direction) {
  const idx = groups.value.findIndex(g => g.id === id)
  const target = idx + direction
  if (idx < 0 || target < 0 || target >= groups.value.length) return
  const next = [...groups.value]
  ;[next[idx], next[target]] = [next[target], next[idx]]
  groups.value = next
}

function removeGroup(id) {
  groups.value = groups.value.filter(g => g.id !== id)
  tasks.value = removeTaskGroup(tasks.value, id)
}

// Weekly plan actions
function generateWeek(offset) {
  const weekRange = offset === 0 ? thisWeekRange.value : nextWeekRange.value
  const shouldCarry = offset === 0 && weeklyConfig.value.autoCarryOver
  const result = createWeekPlan({
    tasks: tasks.value,
    groups: groups.value,
    weekRange,
    config: weeklyConfig.value,
    carryOver: shouldCarry,
    baseDate: new Date(clock.value),
    weekOffset: offset,
  })
  if (!result.created) {
    ElMessage.info(`周分组「${weekRange.groupName}」已存在`)
    return
  }
  groups.value = result.groups
  tasks.value = result.tasks
  newGroupId.value = result.group.id
  ElMessage.success(
    result.carriedCount > 0
      ? `已生成「${result.group.name}」，并带入 ${result.carriedCount} 项上周未完成任务`
      : `已生成「${result.group.name}」`,
  )
}

function manualCarryOver() {
  if (!thisWeekGroup.value) {
    const result = createWeekPlan({
      tasks: tasks.value,
      groups: groups.value,
      weekRange: thisWeekRange.value,
      config: weeklyConfig.value,
      carryOver: true,
      baseDate: new Date(clock.value),
      weekOffset: 0,
    })
    groups.value = result.groups
    tasks.value = result.tasks
    newGroupId.value = result.group.id
    ElMessage.success(
      result.carriedCount > 0
        ? `已生成「${result.group.name}」，并带入 ${result.carriedCount} 项上周未完成任务`
        : `已生成「${result.group.name}」，上周暂无未完成任务`,
    )
    return
  }
  const carried = carryOverFromPreviousWeek({
    tasks: tasks.value,
    groups: groups.value,
    targetWeekRange: thisWeekRange.value,
    baseDate: new Date(clock.value),
    targetWeekOffset: 0,
  })
  if (carried.carriedCount === 0) {
    ElMessage.info('上周暂无未完成任务可带入')
    return
  }
  tasks.value = carried.tasks
  groups.value = carried.groups
  ElMessage.success(`已从「${carried.sourceGroupName}」带入 ${carried.carriedCount} 项未完成任务到「未规划」`)
}

function toggleGroupCollapsed(id) {
  groups.value = groups.value.map(g => g.id === id ? { ...g, collapsed: !g.collapsed } : g)
}

async function updateHolidays(targetYear) {
  if (holidayBusy.value) return
  holidayBusy.value = true
  holidayMessage.value = `正在更新 ${targetYear} 年及相邻年份…`
  const nextCache = { ...holidayCache.value }
  let updated = 0
  let missing = 0
  try {
    for (const y of [targetYear - 1, targetYear, targetYear + 1]) {
      try {
        const result = await fetchHolidayYear(y)
        if (result) {
          nextCache[y] = result
          updated++
        } else {
          missing++
        }
      } catch {
        missing++
      }
    }
    holidayCache.value = nextCache
    saveHolidayCache(nextCache)
    holidayMessage.value = updated > 0
      ? `已更新 ${updated} 个年份的节假日数据${missing ? `（${missing} 个年份暂未公布或网络失败）` : ''}。`
      : '未能获取到新的节假日数据，已保留原缓存。'
  } finally {
    holidayBusy.value = false
  }
}

function showToast(message) {
  toast.value = message
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 8000)
}

function tick() {
  const now = Date.now()
  clock.value = now
  if (!authorized.value) return
  const expanded = expandRecurringTasks(tasks.value, now, taskPlacement.value, holidayCache.value)
  if (expanded !== tasks.value) tasks.value = expanded
  const due = flattenTasks(expanded).filter(t =>
    !t.done && !t.repeatPending && t.reminderAt && Date.parse(t.reminderAt) <= now
    && remindedMap[t.id] !== t.reminderAt,
  )
  if (due.length) {
    for (const task of due) remindedMap[task.id] = task.reminderAt
    saveReminded(remindedMap)
    showToast(due.map(t => `待办提醒：${t.text}`).join('；'))
  }
}

function beforeUnload(event) {
  if (!dirty.value && !saving.value && !conflict.value) return
  event.preventDefault()
  event.returnValue = true
}

function onFocus() {
  tick()
  void checkRemoteUpdates(false)
}

function onVisibility() {
  if (document.visibilityState === 'visible') {
    tick()
    void checkRemoteUpdates(false)
  }
}

onMounted(() => {
  refresh()
  tickTimer = window.setInterval(tick, 5000)
  window.addEventListener('focus', onFocus)
  document.addEventListener('visibilitychange', onVisibility)
  window.addEventListener('beforeunload', beforeUnload)
})

onBeforeUnmount(() => {
  loadAbort?.abort()
  clearTimeout(saveTimer)
  clearTimeout(toastTimer)
  clearInterval(tickTimer)
  window.removeEventListener('focus', onFocus)
  document.removeEventListener('visibilitychange', onVisibility)
  window.removeEventListener('beforeunload', beforeUnload)
})
</script>

<template>
  <div class="todo-page">
    <header class="todo-header">
      <div class="todo-title">
        <span class="todo-icon"><ListTodo :size="26" :stroke-width="1.7" /></span>
        <div>
          <h1>待办事项</h1>
          <p>{{ todayLabel }} · <span v-if="authorized">版本 v{{ version }} · {{ syncStatus }}</span><span v-else>需要访问口令</span></p>
        </div>
      </div>
      <div v-if="authorized" class="todo-actions">
        <ElButton text @click="weeklyOpen = !weeklyOpen"><CalendarRange :size="16" />周计划</ElButton>
        <ElButton text @click="calendarOpen = true"><CalendarDays :size="16" />工作日历</ElButton>
        <ElButton text @click="groupEditorOpen = !groupEditorOpen"><Tags :size="16" />分组</ElButton>
        <ElButton text @click="settingsOpen = !settingsOpen"><Settings :size="16" />设置</ElButton>
        <ElButton text :disabled="loading || saving" @click="deferredConflict ? reopenConflict() : dirty ? persistNow() : checkRemoteUpdates(true)">
          <RefreshCw :size="15" />{{ deferredConflict ? '查看冲突' : dirty ? '立即保存' : '同步' }}
        </ElButton>
      </div>
    </header>

    <p v-if="loading && !authorized" class="status-card" role="status">正在验证访问权限…</p>
    <section v-else-if="locked" class="unlock-card aurora-card" aria-labelledby="todo-unlock-title">
      <span class="lock-icon"><LockKeyhole :size="24" :stroke-width="1.6" /></span>
      <h2 id="todo-unlock-title">验证访问口令</h2>
      <p>请输入「待办事项」访问口令，验证后在有效期内可读写云端待办。</p>
      <form @submit.prevent="unlock">
        <label for="todo-passcode">待办口令</label>
        <ElInput id="todo-passcode" v-model="passcode" type="password" show-password maxlength="72"
          autocomplete="off" placeholder="输入口令" />
        <p v-if="unlockError" class="error-text" role="alert">{{ unlockError }}</p>
        <ElButton native-type="submit" type="primary" :loading="unlocking" :disabled="!passcode.trim()">进入待办</ElButton>
      </form>
    </section>
    <p v-else-if="loadError" class="status-card" role="alert">{{ loadError }} <ElButton text @click="refresh">重试</ElButton></p>

    <main v-else-if="authorized" class="todo-board aurora-card">
      <div class="progress-bar" aria-hidden="true"><span :style="{ width: donePct + '%' }" /></div>

      <div v-if="deferredConflict" class="conflict-banner" role="alert">
        <span>检测到云端新版本 v{{ deferredConflict.remote.version }}，自动保存已暂停。</span>
        <ElButton size="small" type="warning" @click="reopenConflict">查看差异并处理</ElButton>
      </div>

      <section v-if="weeklyOpen" class="sub-panel weekly-panel">
        <div class="sub-panel-head">
          <span class="weekly-head-title">
            <strong>周计划</strong>
            <small class="weekly-badge">本周 {{ thisWeekRange.groupName }}</small>
          </span>
          <ElButton text size="small" @click="weeklyOpen = false">收起</ElButton>
        </div>
        <div class="weekly-actions">
          <ElButton size="small" type="primary" :disabled="Boolean(thisWeekGroup)" @click="generateWeek(0)">
            生成本周（{{ thisWeekRange.groupName }}）
          </ElButton>
          <ElButton size="small" :disabled="Boolean(nextWeekGroup)" @click="generateWeek(1)">
            提前生成下周（{{ nextWeekRange.groupName }}）
          </ElButton>
          <ElButton size="small" :disabled="carryOverCount === 0" @click="manualCarryOver">
            带入上周未完成任务<template v-if="carryOverCount > 0"> ({{ carryOverCount }})</template>
          </ElButton>
        </div>
        <div class="weekly-options">
          <label class="weekly-check">
            <input v-model="weeklyConfig.autoGenerate" type="checkbox" />
            <span>每周首次打开自动生成本周分组</span>
          </label>
          <label class="weekly-check">
            <input v-model="weeklyConfig.autoCarryOver" type="checkbox" />
            <span>生成新周时自动带入上周未完成任务到「未规划」</span>
          </label>
          <label class="weekly-check">
            <input v-model="weeklyConfig.collapsePrevious" type="checkbox" />
            <span>生成新周时自动折叠旧的周分组</span>
          </label>
        </div>
        <div class="weekly-color-row">
          <span>周分组颜色</span>
          <div class="color-picks">
            <button v-for="c in GROUP_COLORS" :key="c" type="button" :style="{ background: c }"
              :aria-pressed="weeklyConfig.groupColor === c" @click="weeklyConfig.groupColor = c" />
          </div>
        </div>
        <small class="hint">按周一至周日生成「未规划」与带星期的每日一级项（确定性 ID 防冲突）；多端同步时建议仅在主力端开启自动生成。</small>
      </section>

      <section v-if="settingsOpen" class="sub-panel">
        <div class="sub-panel-head">
          <strong>新增任务位置</strong>
          <ElButton text size="small" @click="settingsOpen = false">收起</ElButton>
        </div>
        <div class="placement-grid">
          <label v-for="level in [1, 2, 3]" :key="level">
            <span>{{ ['一级任务', '二级任务', '三级任务'][level - 1] }}</span>
            <select :value="taskPlacement['level' + level]"
              @change="taskPlacement = normalizePlacement({ ...taskPlacement, ['level' + level]: $event.target.value })">
              <option value="top">顶部</option>
              <option value="bottom">底部</option>
            </select>
          </label>
        </div>
        <small class="hint">在所属分组或父任务内添加，同时适用于重复任务。数据版本号：v{{ version }}</small>
      </section>

      <section v-if="groupEditorOpen" class="sub-panel">
        <div class="sub-panel-head">
          <strong>任务分组</strong>
          <ElButton text size="small" @click="groupEditorOpen = false; groupForm = { id: '', name: '', color: GROUP_COLORS[0] }">收起</ElButton>
        </div>
        <div class="group-form">
          <ElInput v-model="groupForm.name" maxlength="40" placeholder="分组名称" @keydown.enter.prevent="saveGroup" />
          <div class="color-picks">
            <button v-for="c in GROUP_COLORS" :key="c" type="button" :style="{ background: c }"
              :aria-pressed="groupForm.color === c" @click="groupForm.color = c" />
          </div>
          <ElButton type="primary" :disabled="!groupForm.name.trim()" @click="saveGroup">{{ groupForm.id ? '保存' : '新建' }}</ElButton>
        </div>
        <ul v-if="groups.length" class="group-edit-list">
          <li v-for="(group, index) in groups" :key="group.id">
            <span class="dot" :style="{ background: group.color }" />
            <span class="group-name">{{ group.name }}</span>
            <ElButton text size="small" :disabled="index === 0" aria-label="上移分组" @click="moveGroup(group.id, -1)"><ArrowUp :size="14" /></ElButton>
            <ElButton text size="small" :disabled="index === groups.length - 1" aria-label="下移分组" @click="moveGroup(group.id, 1)"><ArrowDown :size="14" /></ElButton>
            <ElButton text size="small" @click="groupForm = { id: group.id, name: group.name, color: group.color }">编辑</ElButton>
            <ElButton text type="danger" size="small" @click="removeGroup(group.id)">删除</ElButton>
          </li>
        </ul>
      </section>

      <form class="composer" @submit.prevent="addTopTask">
        <Plus :size="17" class="composer-icon" aria-hidden="true" />
        <input v-model="newText" placeholder="添加一件要做的事…" aria-label="新增待办"
          @keydown.tab="e => { if (!e.shiftKey && newText.trim()) { e.preventDefault(); addTopTask() } }" />
        <select v-if="groups.length" v-model="newGroupId" aria-label="新任务所属分组">
          <option value="">未分组</option>
          <option v-for="group in groups" :key="group.id" :value="group.id">{{ group.name }}</option>
        </select>
        <ElButton native-type="submit" type="primary" :disabled="!newText.trim()">添加</ElButton>
      </form>

      <p v-if="missingHolidayNotice" class="holiday-notice">
        部分重复任务缺少对应年份的节假日数据，已暂停生成或提醒，请在「工作日历」中手动更新。
      </p>

      <section class="task-section" aria-label="待办列表">
        <ul v-if="ungrouped(false).length" class="task-list">
          <TodoTaskRow v-for="task in ungrouped(false)" :key="task.id"
            :task="task" :depth="1" :groups="groups" :calendar="holidayCache" :clock="clock"
            :focus-id="focusId" :drag-id="dragId"
            @toggle-fold="id => tasks = mapTask(tasks, id, t => ({ ...t, collapsed: !t.collapsed }))"
            @toggle-done="({ id, done }) => tasks = setChecked(tasks, id, done)"
            @update-text="({ id, text }) => tasks = mapTask(tasks, id, t => ({ ...t, text }))"
            @add-sibling="addSibling"
            @add-child="addChild"
            @remove="confirmRemove"
            @sort-children="({ id, mode }) => tasks = sortTaskChildren(tasks, id, mode)"
            @set-group="({ id, groupId }) => tasks = mapTask(tasks, id, t => ({ ...t, groupId }))"
            @set-list-style="({ id, style }) => tasks = mapTask(tasks, id, t => ({ ...t, childListStyle: style }))"
            @set-reminder="setReminder"
            @set-repeat="({ id, repeat }) => tasks = mapTask(tasks, id, t => alignHolidayTask({ ...resetRepeat(t), repeat }, holidayCache))"
            @drag-start="id => dragId = id"
            @drag-end="dragId = ''"
            @drop-on="targetId => { tasks = reorderTasks(tasks, dragId, targetId); dragId = '' }"
            @focused="focusId = ''" />
        </ul>

        <template v-for="group in groups" :key="'active-' + group.id">
          <div v-if="grouped(false, group.id).length" class="group-block">
            <div class="group-header" :style="{ '--group-color': group.color }">
              <button type="button" class="group-toggle" @click="toggleGroupCollapsed(group.id)">
                <span class="dot" /><strong>{{ group.name }}</strong><small>{{ grouped(false, group.id).length }} 项</small>
              </button>
              <TodoSortMenu v-if="grouped(false, group.id).length >= 2" label="排序分组任务"
                @sort="mode => tasks = sortGroupTasks(tasks, group.id, false, mode)" />
              <button type="button" class="group-fold" @click="toggleGroupCollapsed(group.id)">
                <ChevronRight v-if="group.collapsed" :size="15" /><ChevronDown v-else :size="15" />
              </button>
            </div>
            <ul v-if="!group.collapsed" class="task-list">
              <TodoTaskRow v-for="task in grouped(false, group.id)" :key="task.id"
                :task="task" :depth="1" :groups="groups" :calendar="holidayCache" :clock="clock"
                :focus-id="focusId" :drag-id="dragId"
                @toggle-fold="id => tasks = mapTask(tasks, id, t => ({ ...t, collapsed: !t.collapsed }))"
                @toggle-done="({ id, done }) => tasks = setChecked(tasks, id, done)"
                @update-text="({ id, text }) => tasks = mapTask(tasks, id, t => ({ ...t, text }))"
                @add-sibling="addSibling"
                @add-child="addChild"
                @remove="confirmRemove"
                @sort-children="({ id, mode }) => tasks = sortTaskChildren(tasks, id, mode)"
                @set-group="({ id, groupId }) => tasks = mapTask(tasks, id, t => ({ ...t, groupId }))"
                @set-list-style="({ id, style }) => tasks = mapTask(tasks, id, t => ({ ...t, childListStyle: style }))"
                @set-reminder="setReminder"
                @set-repeat="({ id, repeat }) => tasks = mapTask(tasks, id, t => alignHolidayTask({ ...resetRepeat(t), repeat }, holidayCache))"
                @drag-start="id => dragId = id"
                @drag-end="dragId = ''"
                @drop-on="targetId => { tasks = reorderTasks(tasks, dragId, targetId); dragId = '' }"
                @focused="focusId = ''" />
            </ul>
          </div>
        </template>

        <div v-if="!tasks.some(t => !t.done)" class="empty-state">
          <CircleCheckBig :size="36" :stroke-width="1.4" aria-hidden="true" />
          <span>今天，先做好一件事。</span>
        </div>
      </section>

      <section class="completed-section" aria-label="已完成">
        <div class="completed-head">
          <button type="button" class="completed-toggle" @click="completedOpen = !completedOpen">
            <ChevronRight v-if="!completedOpen" :size="15" /><ChevronDown v-else :size="15" />
            <span>已完成</span>
            <small v-if="doneCount">{{ doneCount }}</small>
          </button>
          <ElButton v-if="doneCount" text type="danger" size="small" @click="confirmClearAll">清理全部</ElButton>
        </div>
        <template v-if="completedOpen">
          <ul v-if="ungrouped(true).length" class="task-list">
            <TodoTaskRow v-for="task in ungrouped(true)" :key="task.id"
              :task="task" :depth="1" :groups="groups" :calendar="holidayCache" :clock="clock"
              :focus-id="focusId" :drag-id="dragId"
              @toggle-fold="id => tasks = mapTask(tasks, id, t => ({ ...t, collapsed: !t.collapsed }))"
              @toggle-done="({ id, done }) => tasks = setChecked(tasks, id, done)"
              @update-text="({ id, text }) => tasks = mapTask(tasks, id, t => ({ ...t, text }))"
              @add-sibling="addSibling"
              @add-child="addChild"
              @remove="confirmRemove"
              @sort-children="({ id, mode }) => tasks = sortTaskChildren(tasks, id, mode)"
              @set-group="({ id, groupId }) => tasks = mapTask(tasks, id, t => ({ ...t, groupId }))"
              @set-list-style="({ id, style }) => tasks = mapTask(tasks, id, t => ({ ...t, childListStyle: style }))"
              @set-reminder="setReminder"
              @set-repeat="({ id, repeat }) => tasks = mapTask(tasks, id, t => alignHolidayTask({ ...resetRepeat(t), repeat }, holidayCache))"
              @drag-start="id => dragId = id"
              @drag-end="dragId = ''"
              @drop-on="targetId => { tasks = reorderTasks(tasks, dragId, targetId); dragId = '' }"
              @focused="focusId = ''" />
          </ul>
          <template v-for="group in groups" :key="'done-' + group.id">
            <div v-if="grouped(true, group.id).length" class="group-block">
              <div class="group-header" :style="{ '--group-color': group.color }">
                <button type="button" class="group-toggle" @click="toggleGroupCollapsed(group.id)">
                  <span class="dot" /><strong>{{ group.name }}</strong><small>{{ grouped(true, group.id).length }} 项</small>
                </button>
                <TodoSortMenu v-if="grouped(true, group.id).length >= 2" label="排序分组任务"
                  @sort="mode => tasks = sortGroupTasks(tasks, group.id, true, mode)" />
                <button type="button" class="group-clear" title="清空已完成分组" @click="confirmClearGroup(group)">
                  <X :size="14" />
                </button>
              </div>
              <ul v-if="!group.collapsed" class="task-list">
                <TodoTaskRow v-for="task in grouped(true, group.id)" :key="task.id"
                  :task="task" :depth="1" :groups="groups" :calendar="holidayCache" :clock="clock"
                  :focus-id="focusId" :drag-id="dragId"
                  @toggle-fold="id => tasks = mapTask(tasks, id, t => ({ ...t, collapsed: !t.collapsed }))"
                  @toggle-done="({ id, done }) => tasks = setChecked(tasks, id, done)"
                  @update-text="({ id, text }) => tasks = mapTask(tasks, id, t => ({ ...t, text }))"
                  @add-sibling="addSibling"
                  @add-child="addChild"
                  @remove="confirmRemove"
                  @sort-children="({ id, mode }) => tasks = sortTaskChildren(tasks, id, mode)"
                  @set-group="({ id, groupId }) => tasks = mapTask(tasks, id, t => ({ ...t, groupId }))"
                  @set-list-style="({ id, style }) => tasks = mapTask(tasks, id, t => ({ ...t, childListStyle: style }))"
                  @set-reminder="setReminder"
                  @set-repeat="({ id, repeat }) => tasks = mapTask(tasks, id, t => alignHolidayTask({ ...resetRepeat(t), repeat }, holidayCache))"
                  @drag-start="id => dragId = id"
                  @drag-end="dragId = ''"
                  @drop-on="targetId => { tasks = reorderTasks(tasks, dragId, targetId); dragId = '' }"
                  @focused="focusId = ''" />
              </ul>
            </div>
          </template>
        </template>
      </section>

      <footer class="todo-footer">
        <span>{{ doneCount }} / {{ totalCount }} 项任务完成</span>
        <span :class="{ failed: syncFailed }">
          版本 v{{ version }} · {{ syncStatus }}
          <template v-if="lastSavedAt"> · {{ new Date(lastSavedAt).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) }}</template>
        </span>
      </footer>
    </main>

    <div v-if="toast" class="todo-toast" role="status">
      <Bell :size="15" /><span>{{ toast }}</span>
    </div>

    <TodoCalendarDialog v-model:visible="calendarOpen" :cache="holidayCache" :busy="holidayBusy" :message="holidayMessage"
      @update="updateHolidays" />

    <TodoConflictDialog :conflict="conflict" :busy="saving"
      @use-remote="useRemoteVersion" @use-local="overwriteRemoteVersion" @defer="deferConflict" />
  </div>
</template>

<style scoped>
.todo-page { max-width: 920px; margin: 0 auto; padding: 28px 0 64px; }
.todo-header { display: flex; justify-content: space-between; align-items: center; gap: 16px; flex-wrap: wrap; margin-bottom: 20px; }
.todo-title { display: flex; align-items: center; gap: 14px; }
.todo-icon { width: 50px; height: 50px; border-radius: 14px; display: grid; place-items: center; background: var(--color-accent-soft); color: var(--color-accent); }
.todo-title h1 { font-size: clamp(26px, 4vw, 34px); }
.todo-title p { margin-top: 2px; font-size: 13px; color: var(--color-muted); font-variant-numeric: tabular-nums; }
.todo-actions { display: flex; flex-wrap: wrap; gap: 2px; }
.todo-actions :deep(.el-button) { margin: 0; }
.todo-actions :deep(svg) { margin-right: 4px; }

.status-card, .unlock-card { padding: 36px 24px; text-align: center; }
.unlock-card { max-width: 440px; margin: 28px auto; display: grid; gap: 12px; justify-items: center; }
.lock-icon { width: 48px; height: 48px; border-radius: 50%; display: grid; place-items: center; background: var(--color-accent-soft); color: var(--color-accent); }
.unlock-card p { font-size: 14px; color: var(--color-muted); }
.unlock-card form { width: 100%; display: grid; gap: 10px; text-align: left; margin-top: 6px; }
.unlock-card label { font-size: 13px; font-weight: 600; }
.error-text { color: var(--el-color-danger); font-size: 13px; }

.todo-board { padding: 20px; display: grid; gap: 16px; }
.progress-bar { height: 4px; border-radius: 999px; background: color-mix(in srgb, var(--color-border) 60%, transparent); overflow: hidden; }
.progress-bar span { display: block; height: 100%; background: var(--color-accent); transition: width .25s ease; }

.sub-panel { padding: 14px; border: 1px solid var(--color-border); border-radius: 10px; background: var(--color-bg); display: grid; gap: 10px; }
.sub-panel-head { display: flex; justify-content: space-between; align-items: center; }
.placement-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.placement-grid label { display: grid; gap: 4px; font-size: 13px; }
.weekly-head-title { display: inline-flex; align-items: center; gap: 8px; }
.weekly-badge {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--color-accent);
  background: var(--color-accent-soft);
  font-variant-numeric: tabular-nums;
}
.weekly-actions { display: flex; flex-wrap: wrap; gap: 8px; }
.weekly-actions :deep(.el-button) { margin: 0; }
.weekly-options { display: grid; gap: 6px; }
.weekly-check { display: flex; align-items: center; gap: 8px; font-size: 13px; cursor: pointer; width: fit-content; }
.weekly-check input { width: 15px; height: 15px; accent-color: var(--color-accent); cursor: pointer; margin: 0; }
.weekly-color-row { display: flex; align-items: center; gap: 10px; font-size: 13px; }
.placement-grid select, .composer select { height: 34px; padding: 4px 8px; border: 1px solid var(--color-border); border-radius: 6px; background: var(--color-surface); color: var(--color-text); }
.hint { font-size: 12px; color: var(--color-muted); }

.group-form { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.group-form :deep(.el-input) { flex: 1 1 160px; }
.color-picks { display: flex; gap: 6px; }
.color-picks button { width: 22px; height: 22px; border-radius: 50%; border: 2px solid transparent; cursor: pointer; }
.color-picks button[aria-pressed='true'] { border-color: var(--color-text); }
.group-edit-list { list-style: none; padding: 0; display: grid; gap: 6px; }
.group-edit-list li { display: flex; align-items: center; gap: 6px; font-size: 13px; }
.group-edit-list .group-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.dot { width: 8px; height: 8px; border-radius: 50%; background: var(--group-color, var(--color-accent)); flex-shrink: 0; }

.composer { display: flex; align-items: center; gap: 8px; padding: 6px 8px 6px 12px; border: 1px solid var(--color-border); border-radius: 10px; background: var(--color-surface); }
.composer-icon { color: var(--color-muted); }
.composer input { flex: 1; min-width: 0; height: 36px; border: 0; background: transparent; color: var(--color-text); font-size: 14px; }
.composer input:focus { outline: none; }

.holiday-notice { padding: 8px 12px; border-radius: 8px; font-size: 12px; color: var(--el-color-warning); background: color-mix(in srgb, var(--el-color-warning) 12%, transparent); }
.conflict-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid color-mix(in srgb, var(--el-color-warning) 45%, transparent);
  background: color-mix(in srgb, var(--el-color-warning) 12%, transparent);
  font-size: 13px;
}

.task-section, .completed-section { display: grid; gap: 8px; }
.task-list { margin: 0; padding: 0; display: grid; gap: 2px; }
.group-block { display: grid; gap: 4px; margin-top: 4px; }
.group-header { display: flex; align-items: center; gap: 4px; padding: 4px 6px; border-left: 3px solid var(--group-color); }
.group-toggle { flex: 1; display: flex; align-items: center; gap: 8px; padding: 0; border: 0; background: transparent; color: var(--color-text); font-size: 13px; cursor: pointer; text-align: left; }
.group-toggle small { color: var(--color-muted); font-weight: 400; }
.group-fold, .group-clear { display: inline-grid; place-items: center; width: 26px; height: 26px; border: 0; border-radius: 6px; background: transparent; color: var(--color-muted); cursor: pointer; }
.group-clear:hover { color: var(--el-color-danger); background: color-mix(in srgb, var(--el-color-danger) 12%, transparent); }

.empty-state { display: grid; justify-items: center; gap: 8px; padding: 34px 12px; color: var(--color-muted); font-size: 14px; }
.completed-section { padding-top: 12px; border-top: 1px solid var(--color-border); }
.completed-head { display: flex; justify-content: space-between; align-items: center; }
.completed-toggle { display: inline-flex; align-items: center; gap: 6px; padding: 4px 6px; border: 0; border-radius: 6px; background: transparent; color: var(--color-muted); font-size: 13px; font-weight: 600; cursor: pointer; }
.completed-toggle small { padding: 1px 6px; border-radius: 999px; background: var(--color-accent-soft); color: var(--color-accent); font-size: 11px; }

.todo-footer { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; padding-top: 12px; border-top: 1px solid var(--color-border); font-size: 12px; color: var(--color-muted); font-variant-numeric: tabular-nums; }
.todo-footer .failed { color: var(--el-color-danger); }

.todo-toast { position: fixed; right: 20px; bottom: 20px; z-index: 2000; display: flex; align-items: center; gap: 8px; padding: 10px 14px; border-radius: 10px; background: var(--color-surface); border: 1px solid var(--color-accent); color: var(--color-text); box-shadow: 0 12px 32px rgb(0 0 0 / 24%); font-size: 13px; max-width: min(360px, calc(100vw - 32px)); }
.conflict-body { display: grid; gap: 12px; font-size: 14px; }
.conflict-stats { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; }
.conflict-stats div { padding: 10px; border: 1px solid var(--color-border); border-radius: 8px; display: grid; gap: 4px; font-size: 13px; }
.conflict-stats span { color: var(--color-muted); font-size: 12px; }

@media (max-width: 640px) {
  .todo-page { padding: 18px 0 48px; }
  .todo-board { padding: 14px; }
  .placement-grid { grid-template-columns: 1fr; }
  .composer { flex-wrap: wrap; }
  .composer input { flex: 1 1 160px; }
}
</style>
