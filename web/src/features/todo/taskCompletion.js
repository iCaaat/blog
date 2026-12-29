export const removeDone = xs => xs.filter(t => !t.done).map(t => ({ ...t, children: removeDone(t.children) }))
export const complete = (t, done) => ({ ...t, done, children: t.children.map(c => complete(c, done)) })
export const contains = (t, id) => t.id === id || t.children.some(c => contains(c, id))

export const setChecked = (xs, id, done) => xs.map(t => {
  if (t.id === id) return complete(t, done)
  if (!contains(t, id)) return t
  return { ...t, done: done ? t.done : false, children: setChecked(t.children, id, done) }
})

export const clearCompletedGroup = (xs, groupId) => xs.filter(t => !(t.done && t.groupId === groupId))
