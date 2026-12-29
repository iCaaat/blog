import { GROUP_COLORS, generateTodoId } from './todoSnapshot.js'

export const WEEKLY_CONFIG_KEY = 'blog.todo.weeklyPlan'
export const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
export const UNPLANNED_LABEL = '未规划'

export const DEFAULT_WEEKLY_CONFIG = Object.freeze({
  autoGenerate: false,
  autoCarryOver: false,
  collapsePrevious: true,
  groupColor: GROUP_COLORS[0],
})

const WEEK_GROUP_RE = /^(\d{1,2})\.(\d{1,2})~(\d{1,2})\.(\d{1,2})$/
const DAY_HEADING_RE = /^(\d{1,2})\.(\d{1,2})(?:\s+周[一二三四五六日天])?$/

const pad2 = n => String(n).padStart(2, '0')
const formatMmDd = date => `${pad2(date.getMonth() + 1)}.${pad2(date.getDate())}`
const formatIsoDate = date => `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`

function collectTaskIds(tasks, out = new Set()) {
  if (!Array.isArray(tasks)) return out
  for (const task of tasks) {
    if (task?.id) out.add(task.id)
    if (Array.isArray(task?.children) && task.children.length) collectTaskIds(task.children, out)
  }
  return out
}

function pickId(preferred, usedIds, fallbackFactory) {
  if (preferred && !usedIds.has(preferred)) {
    usedIds.add(preferred)
    return preferred
  }
  let candidate = fallbackFactory()
  while (usedIds.has(candidate)) {
    candidate = fallbackFactory()
  }
  usedIds.add(candidate)
  return candidate
}

function defaultIdFactory() {
  return generateTodoId()
}

export function loadWeeklyConfig() {
  try {
    if (typeof localStorage === 'undefined') return { ...DEFAULT_WEEKLY_CONFIG }
    const raw = JSON.parse(localStorage.getItem(WEEKLY_CONFIG_KEY) || 'null')
    if (!raw || typeof raw !== 'object') return { ...DEFAULT_WEEKLY_CONFIG }
    return {
      autoGenerate: typeof raw.autoGenerate === 'boolean' ? raw.autoGenerate : DEFAULT_WEEKLY_CONFIG.autoGenerate,
      autoCarryOver: typeof raw.autoCarryOver === 'boolean' ? raw.autoCarryOver : DEFAULT_WEEKLY_CONFIG.autoCarryOver,
      collapsePrevious: typeof raw.collapsePrevious === 'boolean' ? raw.collapsePrevious : DEFAULT_WEEKLY_CONFIG.collapsePrevious,
      groupColor: GROUP_COLORS.includes(raw.groupColor) ? raw.groupColor : DEFAULT_WEEKLY_CONFIG.groupColor,
    }
  } catch {
    return { ...DEFAULT_WEEKLY_CONFIG }
  }
}

export function saveWeeklyConfig(config) {
  try {
    if (typeof localStorage === 'undefined') return
    const safe = {
      autoGenerate: Boolean(config?.autoGenerate),
      autoCarryOver: Boolean(config?.autoCarryOver),
      collapsePrevious: Boolean(config?.collapsePrevious),
      groupColor: GROUP_COLORS.includes(config?.groupColor) ? config.groupColor : DEFAULT_WEEKLY_CONFIG.groupColor,
    }
    localStorage.setItem(WEEKLY_CONFIG_KEY, JSON.stringify(safe))
  } catch {
    // Ignore storage quota or private-mode errors
  }
}

export function getWeekRange(baseDate = new Date(), weekOffset = 0) {
  const anchor = baseDate instanceof Date ? new Date(baseDate.getTime()) : new Date(baseDate)
  anchor.setHours(12, 0, 0, 0)
  const day = anchor.getDay()
  const diffToMonday = day === 0 ? -6 : 1 - day
  const monday = new Date(anchor.getTime())
  monday.setDate(anchor.getDate() + diffToMonday + weekOffset * 7)

  const days = []
  for (let i = 0; i < 7; i += 1) {
    const d = new Date(monday.getTime())
    d.setDate(monday.getDate() + i)
    const mmdd = formatMmDd(d)
    const weekday = WEEKDAYS[d.getDay()]
    days.push({
      mmdd,
      weekday,
      label: `${mmdd} ${weekday}`,
      isoDate: formatIsoDate(d),
    })
  }
  const sunday = days[6]
  const mondayStartMs = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate(), 0, 0, 0, 0).getTime()
  return {
    groupName: `${days[0].mmdd}~${sunday.mmdd}`,
    mondayIso: days[0].isoDate,
    sundayIso: sunday.isoDate,
    mondayStartMs,
    days,
  }
}

export function normalizeWeekGroupName(name) {
  const match = WEEK_GROUP_RE.exec(String(name ?? '').trim())
  if (!match) return ''
  return `${pad2(Number(match[1]))}.${pad2(Number(match[2]))}~${pad2(Number(match[3]))}.${pad2(Number(match[4]))}`
}

export function isWeekGroupName(name) {
  return Boolean(normalizeWeekGroupName(name))
}

export function findWeekGroup(groups, weekRange) {
  if (!Array.isArray(groups) || !weekRange?.groupName) return null
  return groups.find(g => normalizeWeekGroupName(g.name) === weekRange.groupName) || null
}

export function findPreviousWeekGroup(groups, targetWeekRange, baseDate = new Date(), targetWeekOffset = 0) {
  if (!Array.isArray(groups) || !targetWeekRange?.groupName) return null
  const exactPrev = getWeekRange(baseDate, targetWeekOffset - 1)
  const matchedPrev = findWeekGroup(groups, exactPrev)
  if (matchedPrev) return matchedPrev
  return groups.find(g => isWeekGroupName(g.name) && normalizeWeekGroupName(g.name) !== targetWeekRange.groupName) || null
}

export function isWeekTemplateHeading(text) {
  const trimmed = String(text ?? '').trim()
  return trimmed === UNPLANNED_LABEL || DAY_HEADING_RE.test(trimmed)
}

export function isTodayHeading(text, clock = Date.now()) {
  const trimmed = String(text ?? '').trim()
  const match = DAY_HEADING_RE.exec(trimmed)
  if (!match) return false
  const now = new Date(clock)
  return Number(match[1]) === now.getMonth() + 1 && Number(match[2]) === now.getDate()
}

function maxTaskDepth(task) {
  const children = Array.isArray(task?.children) ? task.children : []
  if (!children.length) return 1
  return 1 + Math.max(...children.map(maxTaskDepth))
}

export function countCarryOverCandidates({
  tasks,
  groups,
  targetWeekRange,
  baseDate = new Date(),
  targetWeekOffset = 0,
}) {
  const prevGroup = findPreviousWeekGroup(groups, targetWeekRange, baseDate, targetWeekOffset)
  if (!prevGroup || !Array.isArray(tasks)) return 0
  let count = 0
  for (const task of tasks) {
    if ((task.groupId || '') !== prevGroup.id) continue
    if (isWeekTemplateHeading(task.text)) {
      count += (task.children || []).filter(child => !child.done).length
    } else if (!task.done) {
      count += 1
    }
  }
  return count
}

export function carryOverFromPreviousWeek({
  tasks,
  groups,
  targetWeekRange,
  baseDate = new Date(),
  targetWeekOffset = 0,
  idFactory = defaultIdFactory,
}) {
  const targetGroup = findWeekGroup(groups, targetWeekRange)
  const prevGroup = findPreviousWeekGroup(groups, targetWeekRange, baseDate, targetWeekOffset)
  if (!targetGroup || !prevGroup) {
    return { tasks, groups, carriedCount: 0, sourceGroupName: prevGroup?.name || '' }
  }

  const movedForUnplanned = []
  let carriedCount = 0
  const remainingTasks = []

  for (const task of tasks) {
    if ((task.groupId || '') !== prevGroup.id) {
      remainingTasks.push(task)
      continue
    }

    if (isWeekTemplateHeading(task.text)) {
      const children = Array.isArray(task.children) ? task.children : []
      const keepChildren = []
      for (const child of children) {
        if (!child.done) {
          movedForUnplanned.push({ ...child, groupId: '' })
          carriedCount += 1
        } else {
          keepChildren.push(child)
        }
      }
      remainingTasks.push({ ...task, children: keepChildren })
      continue
    }

    if (!task.done) {
      if (maxTaskDepth(task) <= 2) {
        movedForUnplanned.push({ ...task, groupId: '' })
        carriedCount += 1
      } else {
        // Standalone depth-3 task stays at level 1 in target week to avoid exceeding max depth 3.
        remainingTasks.push({ ...task, groupId: targetGroup.id })
        carriedCount += 1
      }
      continue
    }

    remainingTasks.push(task)
  }

  if (carriedCount === 0) {
    return { tasks, groups, carriedCount: 0, sourceGroupName: prevGroup.name }
  }

  let nextTasks = remainingTasks
  if (movedForUnplanned.length > 0) {
    const unplannedIdx = nextTasks.findIndex(
      t => (t.groupId || '') === targetGroup.id && String(t.text ?? '').trim() === UNPLANNED_LABEL,
    )
    if (unplannedIdx >= 0) {
      const unplannedTask = nextTasks[unplannedIdx]
      nextTasks = nextTasks.map((t, idx) => idx === unplannedIdx
        ? {
            ...unplannedTask,
            done: false,
            collapsed: false,
            children: [...(unplannedTask.children || []), ...movedForUnplanned],
          }
        : t)
    } else {
      const usedTaskIds = collectTaskIds(nextTasks)
      const newUnplanned = {
        id: pickId(`week-unplanned-${targetWeekRange.mondayIso}`, usedTaskIds, idFactory),
        text: UNPLANNED_LABEL,
        done: false,
        collapsed: false,
        children: movedForUnplanned,
        reminder: '',
        groupId: targetGroup.id,
      }
      const firstTargetIdx = nextTasks.findIndex(t => (t.groupId || '') === targetGroup.id)
      if (firstTargetIdx >= 0) {
        nextTasks = [
          ...nextTasks.slice(0, firstTargetIdx),
          newUnplanned,
          ...nextTasks.slice(firstTargetIdx),
        ]
      } else {
        nextTasks = [newUnplanned, ...nextTasks]
      }
    }
  }

  const nextGroups = groups.map(g => g.id === targetGroup.id ? { ...g, collapsed: false } : g)
  return {
    tasks: nextTasks,
    groups: nextGroups,
    carriedCount,
    sourceGroupName: prevGroup.name,
  }
}

export function createWeekPlan({
  tasks,
  groups,
  weekRange,
  config = DEFAULT_WEEKLY_CONFIG,
  carryOver = false,
  baseDate = new Date(),
  weekOffset = 0,
  idFactory = defaultIdFactory,
}) {
  const existing = findWeekGroup(groups, weekRange)
  if (existing) {
    return {
      created: false,
      group: existing,
      tasks,
      groups,
      carriedCount: 0,
      sourceGroupName: '',
    }
  }

  const color = GROUP_COLORS.includes(config?.groupColor) ? config.groupColor : DEFAULT_WEEKLY_CONFIG.groupColor
  const usedGroupIds = new Set(groups.map(g => g.id))
  const usedTaskIds = collectTaskIds(tasks)
  const newGroup = {
    id: pickId(`week-group-${weekRange.mondayIso}`, usedGroupIds, idFactory),
    name: weekRange.groupName,
    color,
    collapsed: false,
  }

  const previousGroups = config?.collapsePrevious
    ? groups.map(g => isWeekGroupName(g.name) ? { ...g, collapsed: true } : g)
    : [...groups]

  const templateTasks = [
    { id: pickId(`week-unplanned-${weekRange.mondayIso}`, usedTaskIds, idFactory), text: UNPLANNED_LABEL },
    ...weekRange.days.map(d => ({ id: pickId(`week-day-${d.isoDate}`, usedTaskIds, idFactory), text: d.label })),
  ].map(({ id, text }) => ({
    id,
    text,
    done: false,
    collapsed: false,
    children: [],
    reminder: '',
    groupId: newGroup.id,
  }))

  let nextGroups = [newGroup, ...previousGroups]
  let nextTasks = [...templateTasks, ...tasks]
  let carriedCount = 0
  let sourceGroupName = ''

  if (carryOver) {
    const carried = carryOverFromPreviousWeek({
      tasks: nextTasks,
      groups: nextGroups,
      targetWeekRange: weekRange,
      baseDate,
      targetWeekOffset: weekOffset,
      idFactory,
    })
    nextTasks = carried.tasks
    nextGroups = carried.groups
    carriedCount = carried.carriedCount
    sourceGroupName = carried.sourceGroupName
  }

  return {
    created: true,
    group: newGroup,
    tasks: nextTasks,
    groups: nextGroups,
    carriedCount,
    sourceGroupName,
  }
}
