import assert from 'node:assert/strict'
import test from 'node:test'
import { clearCompletedGroup, removeDone, setChecked } from '../src/features/todo/taskCompletion.js'
import { removeTaskGroup } from '../src/features/todo/taskGroups.js'
import { formatListMarker } from '../src/features/todo/taskNumbering.js'
import { insertTask, normalizePlacement, positionAt } from '../src/features/todo/taskPlacement.js'
import { sortGroupTasks, sortTaskChildren, sortTasks } from '../src/features/todo/taskSorting.js'
import { expandRecurringTasks } from '../src/features/todo/recurrence.js'
import { BUILTIN_HOLIDAYS, dayInfo } from '../src/features/todo/holidays.js'
import { fingerprintTodoData, generateTodoId, normalizeTodoData } from '../src/features/todo/todoSnapshot.js'
import { diffTodoData } from '../src/features/todo/todoDiff.js'
import {
  DEFAULT_WEEKLY_CONFIG,
  carryOverFromPreviousWeek,
  countCarryOverCandidates,
  createWeekPlan,
  findWeekGroup,
  getWeekRange,
  isTodayHeading,
  normalizeWeekGroupName,
} from '../src/features/todo/weeklyPlan.js'

const task = (id, text, extra = {}) => ({
  id,
  text,
  done: false,
  collapsed: false,
  groupId: '',
  children: [],
  ...extra,
})

test('checking parent completes descendants and unchecking child reopens ancestors', () => {
  const tree = [task('p', '父任务', {
    children: [task('c', '子任务', { children: [task('g', '孙任务')] })],
  })]
  const checked = setChecked(tree, 'p', true)
  assert.equal(checked[0].done, true)
  assert.equal(checked[0].children[0].done, true)
  assert.equal(checked[0].children[0].children[0].done, true)

  const reopened = setChecked(checked, 'g', false)
  assert.equal(reopened[0].done, false)
  assert.equal(reopened[0].children[0].done, false)
  assert.equal(reopened[0].children[0].children[0].done, false)

  assert.equal(removeDone(checked).length, 0)
})

test('group clearing and removal keep unrelated tasks intact', () => {
  const items = [
    task('a', 'A', { done: true, groupId: 'g1' }),
    task('b', 'B', { done: false, groupId: 'g1' }),
    task('c', 'C', { done: true, groupId: 'g2' }),
  ]
  assert.deepEqual(clearCompletedGroup(items, 'g1').map(t => t.id), ['b', 'c'])
  const ungrouped = removeTaskGroup(items, 'g1')
  assert.equal(ungrouped[0].groupId, '')
  assert.equal(ungrouped[2].groupId, 'g2')
})

test('list markers, placement and sorting match desktop Todo rules', () => {
  assert.equal(formatListMarker('decimal', 0), '1.')
  assert.equal(formatListMarker('parenthesized', 1), '(2)')
  assert.equal(formatListMarker('lower-alpha', 26), 'aa.')
  assert.equal(formatListMarker('upper-alpha', 0), 'A.')
  assert.equal(formatListMarker('', 0), '')

  const placement = normalizePlacement({ level1: 'top', level2: 'invalid' })
  assert.equal(positionAt(placement, 1), 'top')
  assert.equal(positionAt(placement, 2), 'bottom')
  assert.deepEqual(insertTask(['b'], 'a', 'top'), ['a', 'b'])

  const items = [
    task('none', '无提醒'),
    task('late', '晚', { reminderAt: '2026-12-30T10:00:00.000Z' }),
    task('early', '早', { reminderAt: '2026-12-29T10:00:00.000Z' }),
  ]
  assert.deepEqual(sortTasks(items, 'reminder-asc').map(t => t.id), ['early', 'late', 'none'])
  assert.deepEqual(sortTasks(items, 'reminder-desc').map(t => t.id), ['late', 'early', 'none'])

  const parent = [task('p', '父', { children: items })]
  assert.deepEqual(sortTaskChildren(parent, 'p', 'reminder-asc')[0].children.map(t => t.id), ['early', 'late', 'none'])

  const grouped = [
    task('x', '乙', { groupId: 'g1' }),
    task('y', '其他', { groupId: 'g2' }),
    task('z', '甲', { groupId: 'g1' }),
  ]
  assert.deepEqual(sortGroupTasks(grouped, 'g1', false, 'name-asc').map(t => t.id), ['z', 'y', 'x'])
})

test('recurrence expands daily tasks and holiday calendar exposes builtin 2026 data', () => {
  assert.equal(dayInfo(new Date('2026-01-01T12:00:00'), BUILTIN_HOLIDAYS).holiday, true)
  const daily = [task('d1', '每天打卡', {
    repeat: 'daily',
    reminderAt: new Date('2026-12-20T09:00:00+08:00').toISOString(),
    reminder: '2026-12-20T09:00',
  })]
  const expanded = expandRecurringTasks(daily, Date.parse('2026-12-22T10:00:00+08:00'), { level1: 'bottom', level2: 'bottom', level3: 'bottom' }, BUILTIN_HOLIDAYS)
  assert.equal(expanded.length, 3)
  assert.equal(expanded[0].repeatArchived, true)
  assert.equal(expanded[2].repeatArchived, false)
  assert.equal(expanded[2].repeatIndex, 2)
})

test('snapshot normalization strips local-only remindedAt and repeatPending fields', () => {
  const a = normalizeTodoData({
    tasks: [task('1', '任务', { remindedAt: '2026-12-29T00:00:00Z', repeatPending: true })],
    groups: [],
    taskPlacement: { level1: 'top', level2: 'bottom', level3: 'bottom' },
  })
  const b = normalizeTodoData({
    tasks: [task('1', '任务')],
    groups: [],
    taskPlacement: { level1: 'top', level2: 'bottom', level3: 'bottom' },
  })
  assert.equal(fingerprintTodoData(a), fingerprintTodoData(b))
})

test('diffTodoData reports task, group and placement differences accurately', () => {
  const base = {
    groups: [{ id: 'g1', name: '日常', color: '#4b9b72', collapsed: false }],
    tasks: [
      task('t1', '原任务', { groupId: 'g1', done: false, repeat: 'daily' }),
      task('t2', '仅云端', { groupId: 'g1' }),
    ],
    taskPlacement: { level1: 'bottom', level2: 'bottom', level3: 'bottom' },
  }
  assert.equal(diffTodoData(base, base).hasChanges, false)

  const local = {
    groups: [
      { id: 'g1', name: '每日', color: '#4f83bd', collapsed: false },
      { id: 'g2', name: '工作', color: '#c58a3d', collapsed: false },
    ],
    tasks: [
      task('t1', '已改文案', { groupId: 'g1', done: true, repeat: 'workday' }),
      task('t3', '仅本地', { groupId: 'g2' }),
    ],
    taskPlacement: { level1: 'top', level2: 'bottom', level3: 'bottom' },
  }
  const diff = diffTodoData(local, base)
  assert.equal(diff.hasChanges, true)
  assert.equal(diff.tasks.localOnly.length, 1)
  assert.equal(diff.tasks.remoteOnly.length, 1)
  assert.equal(diff.tasks.changed.length, 1)
  assert.deepEqual(diff.tasks.changed[0].changes.map(c => c.field), ['文案', '状态', '重复'])
  assert.equal(diff.groups.localOnly.length, 1)
  assert.equal(diff.groups.changed.length, 1)
  assert.equal(diff.placement.length, 1)
})

test('weekly plan computes cross-year Monday-Sunday range and matches unpadded names', () => {
  const tuesday = getWeekRange(new Date('2026-12-29T10:00:00'), 0)
  assert.equal(tuesday.groupName, '12.28~01.03')
  assert.equal(tuesday.days.length, 7)
  assert.equal(tuesday.days[0].label, '12.28 周一')
  assert.equal(tuesday.days[1].label, '12.29 周二')
  assert.equal(tuesday.days[6].label, '01.03 周日')

  const sunday = getWeekRange(new Date('2027-01-03T20:00:00'), 0)
  assert.equal(sunday.groupName, '12.28~01.03')

  const next = getWeekRange(new Date('2026-12-29T10:00:00'), 1)
  assert.equal(next.groupName, '01.04~01.10')

  assert.equal(normalizeWeekGroupName('12.28~01.3'), '12.28~01.03')
  assert.equal(normalizeWeekGroupName('日常'), '')
  const existing = [{ id: 'g-manual', name: '12.28~01.3', color: '#4b9b72', collapsed: false }]
  assert.equal(findWeekGroup(existing, tuesday)?.id, 'g-manual')

  const clock = new Date('2026-12-29T15:00:00').getTime()
  assert.equal(isTodayHeading('12.29 周二', clock), true)
  assert.equal(isTodayHeading('12.29', clock), true)
  assert.equal(isTodayHeading('12.28 周一', clock), false)
  assert.equal(isTodayHeading('未规划', clock), false)
})

test('createWeekPlan builds 8 headings, collapses previous weeks, and is idempotent', () => {
  let seq = 0
  const idFactory = () => `id-${++seq}`
  const prevRange = getWeekRange(new Date('2026-12-22T10:00:00'), 0)
  const currRange = getWeekRange(new Date('2026-12-29T10:00:00'), 0)
  const prevGroup = { id: 'g-prev', name: prevRange.groupName, color: '#4b9b72', collapsed: false }
  const normalGroup = { id: 'g-normal', name: '日常', color: '#4f83bd', collapsed: false }

  const res = createWeekPlan({
    tasks: [],
    groups: [prevGroup, normalGroup],
    weekRange: currRange,
    config: { autoGenerate: true, autoCarryOver: false, collapsePrevious: true, groupColor: '#8b6bb1' },
    baseDate: new Date('2026-12-29T10:00:00'),
    weekOffset: 0,
    idFactory,
  })
  assert.equal(res.created, true)
  assert.equal(res.groups[0].name, '12.28~01.03')
  assert.equal(res.groups[0].color, '#8b6bb1')
  assert.equal(res.groups[1].collapsed, true)
  assert.equal(res.groups[2].collapsed, false)
  assert.deepEqual(
    res.tasks.map(t => t.text),
    ['未规划', '12.28 周一', '12.29 周二', '12.30 周三', '12.31 周四', '01.01 周五', '01.02 周六', '01.03 周日'],
  )

  const dup = createWeekPlan({
    tasks: res.tasks,
    groups: res.groups,
    weekRange: currRange,
    idFactory,
  })
  assert.equal(dup.created, false)
  assert.equal(dup.tasks.length, res.tasks.length)
})

test('carryOverFromPreviousWeek moves unfinished items safely and preserves depth limit', () => {
  let seq = 0
  const idFactory = () => `c-${++seq}`
  const baseDate = new Date('2026-12-29T10:00:00')
  const prevRange = getWeekRange(baseDate, -1)
  const currRange = getWeekRange(baseDate, 0)

  const prevGroup = { id: 'g-prev', name: prevRange.groupName, color: '#4b9b72', collapsed: false }
  const prevTasks = [
    task('p-unplanned', '未规划', {
      groupId: 'g-prev',
      children: [
        task('u-todo', '上周未规划待办', { children: [task('u-sub', '子步骤')] }),
        task('u-done', '上周已完成', { done: true }),
      ],
    }),
    task('p-day', '12.21 周一', {
      groupId: 'g-prev',
      children: [
        task('d-todo', '顺延任务'),
        task('d-done', '当天已完成', { done: true }),
      ],
    }),
    task('p-deep', '独立三级任务', {
      groupId: 'g-prev',
      children: [task('p-deep-2', '二级', { children: [task('p-deep-3', '三级')] })],
    }),
  ]

  assert.equal(countCarryOverCandidates({ tasks: prevTasks, groups: [prevGroup], targetWeekRange: currRange, baseDate }), 3)

  const created = createWeekPlan({
    tasks: prevTasks,
    groups: [prevGroup],
    weekRange: currRange,
    config: { autoGenerate: true, autoCarryOver: true, collapsePrevious: true, groupColor: '#4b9b72' },
    carryOver: true,
    baseDate,
    idFactory,
  })

  assert.equal(created.carriedCount, 3)
  assert.equal(created.sourceGroupName, prevRange.groupName)

  const targetUnplanned = created.tasks.find(t => t.groupId === created.group.id && t.text === '未规划')
  assert.deepEqual(targetUnplanned.children.map(t => t.id), ['u-todo', 'd-todo'])
  assert.equal(targetUnplanned.children[0].children[0].id, 'u-sub')

  // Deep 3-level standalone task stays at depth 1 inside target week group
  const movedDeep = created.tasks.find(t => t.id === 'p-deep')
  assert.equal(movedDeep.groupId, created.group.id)

  // Completed items remain untouched in previous week
  const prevUnplanned = created.tasks.find(t => t.id === 'p-unplanned')
  assert.deepEqual(prevUnplanned.children.map(t => t.id), ['u-done'])
  const prevDay = created.tasks.find(t => t.id === 'p-day')
  assert.deepEqual(prevDay.children.map(t => t.id), ['d-done'])

  // Second carry-over is a no-op
  const second = carryOverFromPreviousWeek({
    tasks: created.tasks,
    groups: created.groups,
    targetWeekRange: currRange,
    baseDate,
    idFactory,
  })
  assert.equal(second.carriedCount, 0)
})

test('generateTodoId falls back safely when crypto.randomUUID is unavailable', () => {
  const uuidV4Re = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/
  const insecureHttpCrypto = {
    getRandomValues(arr) {
      for (let i = 0; i < arr.length; i += 1) arr[i] = (i * 17 + 5) & 0xff
      return arr
    },
  }
  const fromFallback = generateTodoId(insecureHttpCrypto)
  assert.match(fromFallback, uuidV4Re)

  const fromNoCrypto = generateTodoId(null)
  assert.equal(typeof fromNoCrypto, 'string')
  assert.ok(fromNoCrypto.length > 0)
})

test('weekly plan uses deterministic IDs across devices and defaults autoGenerate off', () => {
  assert.equal(DEFAULT_WEEKLY_CONFIG.autoGenerate, false)
  const range = getWeekRange(new Date('2026-12-29T10:00:00'), 0)
  assert.equal(typeof range.mondayStartMs, 'number')

  let seqA = 0
  let seqB = 100
  const devA = createWeekPlan({
    tasks: [],
    groups: [],
    weekRange: range,
    config: DEFAULT_WEEKLY_CONFIG,
    idFactory: () => `a-${++seqA}`,
  })
  const devB = createWeekPlan({
    tasks: [],
    groups: [],
    weekRange: range,
    config: DEFAULT_WEEKLY_CONFIG,
    idFactory: () => `b-${++seqB}`,
  })

  assert.equal(devA.group.id, 'week-group-2026-12-28')
  assert.equal(devA.tasks[0].id, 'week-unplanned-2026-12-28')
  assert.equal(devA.tasks[1].id, 'week-day-2026-12-28')
  assert.equal(devA.tasks[7].id, 'week-day-2027-01-03')
  assert.equal(
    fingerprintTodoData({ tasks: devA.tasks, groups: devA.groups, taskPlacement: { level1: 'bottom', level2: 'bottom', level3: 'bottom' } }),
    fingerprintTodoData({ tasks: devB.tasks, groups: devB.groups, taskPlacement: { level1: 'bottom', level2: 'bottom', level3: 'bottom' } }),
  )
})
