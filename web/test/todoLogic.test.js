import assert from 'node:assert/strict'
import test from 'node:test'
import { clearCompletedGroup, removeDone, setChecked } from '../src/features/todo/taskCompletion.js'
import { removeTaskGroup } from '../src/features/todo/taskGroups.js'
import { formatListMarker } from '../src/features/todo/taskNumbering.js'
import { insertTask, normalizePlacement, positionAt } from '../src/features/todo/taskPlacement.js'
import { sortGroupTasks, sortTaskChildren, sortTasks } from '../src/features/todo/taskSorting.js'
import { expandRecurringTasks } from '../src/features/todo/recurrence.js'
import { BUILTIN_HOLIDAYS, dayInfo } from '../src/features/todo/holidays.js'
import { fingerprintTodoData, normalizeTodoData } from '../src/features/todo/todoSnapshot.js'
import { diffTodoData } from '../src/features/todo/todoDiff.js'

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
