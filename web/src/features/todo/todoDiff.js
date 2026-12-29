import { normalizeTodoData } from './todoSnapshot.js'

const REPEAT_LABELS = {
  '': '不重复',
  daily: '每天',
  weekly: '每周',
  monthly: '每月',
  yearly: '每年',
  workday: '法定工作日',
  holiday: '法定节假日',
}

const STYLE_LABELS = {
  '': '关闭',
  decimal: '1. 2. 3.',
  parenthesized: '(1) (2) (3)',
  'lower-alpha': 'a. b. c.',
  'upper-alpha': 'A. B. C.',
}

const PLACEMENT_LABELS = { top: '顶部', bottom: '底部' }
const LEVEL_LABELS = { level1: '一级任务', level2: '二级任务', level3: '三级任务' }

function flattenWithMeta(data) {
  const groupNames = new Map(data.groups.map(group => [group.id, group.name]))
  const map = new Map()
  const visit = (items, parentPath, parentId, depth) => {
    items.forEach((task, index) => {
      const path = parentPath ? `${parentPath} / ${task.text || '未命名'}` : (task.text || '未命名')
      map.set(task.id, {
        id: task.id,
        text: task.text || '',
        done: Boolean(task.done),
        groupId: task.groupId || '',
        groupName: task.groupId ? (groupNames.get(task.groupId) || task.groupId) : '未分组',
        parentId,
        depth,
        order: index + 1,
        path,
        reminder: task.reminder || '',
        reminderAt: task.reminderAt || '',
        repeat: task.repeat || '',
        childListStyle: task.childListStyle || '',
      })
      visit(task.children || [], path, task.id, depth + 1)
    })
  }
  visit(data.tasks, '', '', 1)
  return map
}

function formatReminder(item) {
  if (!item.reminderAt) return '无'
  const d = new Date(item.reminderAt)
  if (Number.isNaN(d.getTime())) return item.reminder || item.reminderAt
  return d.toLocaleString('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

export function diffTodoData(localRaw, remoteRaw) {
  const local = normalizeTodoData(localRaw)
  const remote = normalizeTodoData(remoteRaw)

  const localTasks = flattenWithMeta(local)
  const remoteTasks = flattenWithMeta(remote)
  const tasksLocalOnly = []
  const tasksRemoteOnly = []
  const tasksChanged = []

  for (const [id, item] of localTasks) {
    if (!remoteTasks.has(id)) {
      tasksLocalOnly.push(item)
      continue
    }
    const other = remoteTasks.get(id)
    const changes = []
    if (item.text !== other.text) changes.push({ field: '文案', from: other.text || '（空）', to: item.text || '（空）' })
    if (item.done !== other.done) changes.push({ field: '状态', from: other.done ? '已完成' : '待办', to: item.done ? '已完成' : '待办' })
    if (item.groupId !== other.groupId) changes.push({ field: '分组', from: other.groupName, to: item.groupName })
    if (item.reminderAt !== other.reminderAt) changes.push({ field: '提醒', from: formatReminder(other), to: formatReminder(item) })
    if (item.repeat !== other.repeat) changes.push({ field: '重复', from: REPEAT_LABELS[other.repeat] || other.repeat, to: REPEAT_LABELS[item.repeat] || item.repeat })
    if (item.childListStyle !== other.childListStyle) {
      changes.push({ field: '编号', from: STYLE_LABELS[other.childListStyle] || other.childListStyle, to: STYLE_LABELS[item.childListStyle] || item.childListStyle })
    }
    if (item.parentId !== other.parentId || item.depth !== other.depth) {
      changes.push({ field: '层级', from: `第 ${other.depth} 级`, to: `第 ${item.depth} 级` })
    } else if (item.order !== other.order) {
      changes.push({ field: '顺序', from: `第 ${other.order} 位`, to: `第 ${item.order} 位` })
    }
    if (changes.length) {
      tasksChanged.push({ id, path: item.path, local: item, remote: other, changes })
    }
  }

  for (const [id, other] of remoteTasks) {
    if (!localTasks.has(id)) tasksRemoteOnly.push(other)
  }

  const localGroups = new Map(local.groups.map((g, i) => [g.id, { ...g, order: i + 1 }]))
  const remoteGroups = new Map(remote.groups.map((g, i) => [g.id, { ...g, order: i + 1 }]))
  const groupsLocalOnly = []
  const groupsRemoteOnly = []
  const groupsChanged = []

  for (const [id, g] of localGroups) {
    if (!remoteGroups.has(id)) {
      groupsLocalOnly.push(g)
      continue
    }
    const r = remoteGroups.get(id)
    const changes = []
    if (g.name !== r.name) changes.push({ field: '名称', from: r.name, to: g.name })
    if (g.color.toLowerCase() !== r.color.toLowerCase()) changes.push({ field: '颜色', from: r.color, to: g.color })
    if (g.order !== r.order) changes.push({ field: '顺序', from: `第 ${r.order} 位`, to: `第 ${g.order} 位` })
    if (changes.length) groupsChanged.push({ id, name: g.name, changes })
  }
  for (const [id, r] of remoteGroups) {
    if (!localGroups.has(id)) groupsRemoteOnly.push(r)
  }

  const placement = []
  for (const key of ['level1', 'level2', 'level3']) {
    if (local.taskPlacement[key] !== remote.taskPlacement[key]) {
      placement.push({
        label: LEVEL_LABELS[key],
        from: PLACEMENT_LABELS[remote.taskPlacement[key]] || remote.taskPlacement[key],
        to: PLACEMENT_LABELS[local.taskPlacement[key]] || local.taskPlacement[key],
      })
    }
  }

  const summary = {
    localOnlyCount: tasksLocalOnly.length + groupsLocalOnly.length,
    remoteOnlyCount: tasksRemoteOnly.length + groupsRemoteOnly.length,
    changedCount: tasksChanged.length + groupsChanged.length + placement.length,
    localTaskTotal: localTasks.size,
    remoteTaskTotal: remoteTasks.size,
  }
  const hasChanges = summary.localOnlyCount + summary.remoteOnlyCount + summary.changedCount > 0
  return {
    hasChanges,
    summary,
    tasks: { localOnly: tasksLocalOnly, remoteOnly: tasksRemoteOnly, changed: tasksChanged },
    groups: { localOnly: groupsLocalOnly, remoteOnly: groupsRemoteOnly, changed: groupsChanged },
    placement,
    localNormalized: local,
    remoteNormalized: remote,
  }
}
