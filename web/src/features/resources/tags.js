export function tagOptions(items) {
  const names = new Map()
  for (const item of items) {
    for (const name of item.tags ?? []) {
      const key = name.toLowerCase()
      if (!names.has(key)) names.set(key, name)
    }
  }
  return [...names.values()].sort((a, b) => a.localeCompare(b, 'zh-CN'))
}

export function hasTag(item, tag) {
  return !tag || item.tags?.some(name => name.toLowerCase() === tag.toLowerCase())
}
