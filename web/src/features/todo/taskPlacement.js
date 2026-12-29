export const DEFAULT_PLACEMENT = { level1: 'bottom', level2: 'bottom', level3: 'bottom' }

export function normalizePlacement(value) {
  const v = value && typeof value === 'object' ? value : {}
  return {
    level1: v.level1 === 'top' ? 'top' : 'bottom',
    level2: v.level2 === 'top' ? 'top' : 'bottom',
    level3: v.level3 === 'top' ? 'top' : 'bottom',
  }
}

export const positionAt = (placement, depth) =>
  depth === 1 ? placement.level1 : depth === 2 ? placement.level2 : placement.level3

export const insertTask = (items, task, position) =>
  position === 'top' ? [task, ...items] : [...items, task]
