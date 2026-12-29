export const TASK_SORT_OPTIONS = [
  { value: 'reminder-asc', label: '提醒时间：从早到晚' },
  { value: 'reminder-desc', label: '提醒时间：从晚到早' },
  { value: 'name-asc', label: '名称：正序' },
  { value: 'name-desc', label: '名称：倒序' },
]

const names = new Intl.Collator('zh-CN', { numeric: true, sensitivity: 'base' })

export function sortTasks(items, mode) {
  const direction = mode.endsWith('desc') ? -1 : 1
  const compare = (a, b) => {
    if (mode.startsWith('name')) return direction * names.compare(a.text, b.text)
    const at = a.reminderAt ? Date.parse(a.reminderAt) : NaN
    const bt = b.reminderAt ? Date.parse(b.reminderAt) : NaN
    if (!Number.isFinite(at)) return Number.isFinite(bt) ? 1 : 0
    if (!Number.isFinite(bt)) return -1
    return direction * (at - bt)
  }
  const sorted = items.map((task, index) => ({ task, index }))
    .sort((a, b) => compare(a.task, b.task) || a.index - b.index)
    .map(x => x.task)
  return sorted.every((task, index) => task === items[index]) ? items : sorted
}

export function sortTaskChildren(items, parentId, mode) {
  let changed = false
  const next = items.map(task => {
    const children = task.id === parentId
      ? sortTasks(task.children, mode)
      : sortTaskChildren(task.children, parentId, mode)
    if (children === task.children) return task
    changed = true
    return { ...task, children }
  })
  return changed ? next : items
}

export function sortGroupTasks(items, groupId, done, mode) {
  const matches = task => task.groupId === groupId && task.done === done
  const selected = items.filter(matches)
  const sorted = sortTasks(selected, mode)
  if (sorted === selected) return items
  let index = 0
  return items.map(task => matches(task) ? sorted[index++] : task)
}
