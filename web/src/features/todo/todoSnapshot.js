import { normalizePlacement } from './taskPlacement.js'

const SYNC_TASK_FIELDS = [
  'reminder',
  'reminderAt',
  'repeat',
  'childListStyle',
  'repeatSeries',
  'repeatAnchor',
  'repeatIndex',
  'repeatArchived',
]

export const GROUP_COLORS = ['#4b9b72', '#4f83bd', '#c58a3d', '#8b6bb1', '#c76565', '#5e9c9c']

export const emptyTodoData = () => ({
  tasks: [],
  groups: [],
  taskPlacement: normalizePlacement(null),
})

export function normalizeTodoData(raw) {
  const source = raw && typeof raw === 'object' ? raw : {}
  const copyTask = task => {
    const out = {
      id: task.id,
      text: task.text ?? '',
      done: Boolean(task.done),
      collapsed: Boolean(task.collapsed),
      groupId: task.groupId || '',
      children: Array.isArray(task.children) ? task.children.map(copyTask) : [],
    }
    for (const field of SYNC_TASK_FIELDS) {
      if (task[field] !== undefined && task[field] !== null) out[field] = task[field]
    }
    return out
  }
  return {
    tasks: Array.isArray(source.tasks) ? source.tasks.map(copyTask) : [],
    groups: Array.isArray(source.groups)
      ? source.groups.map(group => ({
          id: group.id,
          name: group.name ?? '',
          color: group.color || GROUP_COLORS[0],
          collapsed: Boolean(group.collapsed),
        }))
      : [],
    taskPlacement: normalizePlacement(source.taskPlacement),
  }
}

export const fingerprintTodoData = data => JSON.stringify(normalizeTodoData(data))

export function flattenTasks(items) {
  return items.flatMap(task => [task, ...flattenTasks(task.children || [])])
}
