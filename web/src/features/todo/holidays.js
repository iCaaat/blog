import year2025 from './data/holidays-2025.json' with { type: 'json' }
import year2026 from './data/holidays-2026.json' with { type: 'json' }

export const HOLIDAY_STORAGE_KEY = 'blog.todo.holidays'
export const BUILTIN_HOLIDAYS = { 2025: year2025, 2026: year2026 }

const pad = n => String(n).padStart(2, '0')
export const dateKey = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`

export function parseHolidayYear(value, year) {
  if (!value || value.year !== year || !Array.isArray(value.papers) || !value.papers.every(x => typeof x === 'string') || !Array.isArray(value.days) || value.days.length > 400) {
    throw new Error('节假日数据格式无效')
  }
  const seen = new Set()
  for (const d of value.days) {
    if (!d || typeof d.name !== 'string' || !d.name.trim() || typeof d.isOffDay !== 'boolean'
      || !/^\d{4}-\d{2}-\d{2}$/.test(d.date)
      || dateKey(new Date(`${d.date}T12:00:00`)) !== d.date
      || Math.abs(Number(d.date.slice(0, 4)) - year) > 1
      || seen.has(d.date)) {
      throw new Error('节假日日期格式无效')
    }
    seen.add(d.date)
  }
  return {
    year,
    papers: [...value.papers],
    days: value.days.map(({ name, date, isOffDay }) => ({ name, date, isOffDay })),
    ...(typeof value.updatedAt === 'string' ? { updatedAt: value.updatedAt } : {}),
  }
}

export const hasHolidayYear = (cache, year) => Boolean(cache?.[year]?.papers?.length && cache?.[year]?.days?.length)

export function mergeHolidayCache(value) {
  const result = { ...BUILTIN_HOLIDAYS }
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    for (const [key, item] of Object.entries(value)) {
      try {
        const parsed = parseHolidayYear(item, Number(key))
        if (parsed.papers.length && parsed.days.length) result[key] = parsed
      } catch {}
    }
  }
  return result
}

export function loadHolidayCache() {
  try {
    const raw = localStorage.getItem(HOLIDAY_STORAGE_KEY)
    return mergeHolidayCache(raw ? JSON.parse(raw) : null)
  } catch {
    return { ...BUILTIN_HOLIDAYS }
  }
}

export function saveHolidayCache(cache) {
  try {
    const extras = {}
    for (const [key, item] of Object.entries(cache || {})) {
      if (item?.updatedAt) extras[key] = item
    }
    localStorage.setItem(HOLIDAY_STORAGE_KEY, JSON.stringify(extras))
  } catch {}
}

export function dayInfo(date, cache) {
  const year = date.getFullYear()
  const key = dateKey(date)
  const week = date.getDay()
  let entry
  for (const y of [year - 1, year, year + 1]) {
    entry = cache?.[y]?.days?.find(d => d.date === key) || entry
  }
  const known = hasHolidayYear(cache, year) || Boolean(entry)
  return {
    known,
    work: entry ? !entry.isOffDay : week !== 0 && week !== 6,
    holiday: entry?.isOffDay === true,
    name: entry?.name || '',
    makeup: entry?.isOffDay === false,
  }
}

export const isHolidayRepeat = value => value === 'workday' || value === 'holiday'

export function matchesHoliday(date, repeat, cache) {
  const info = dayInfo(date, cache)
  return info.known ? (repeat === 'workday' ? info.work : info.holiday) : null
}

export function nextHolidayDate(date, repeat, cache) {
  const candidate = new Date(date)
  for (let i = 0; i < 3660; i++) {
    const matches = matchesHoliday(candidate, repeat, cache)
    if (matches === null) return null
    if (matches) return candidate
    candidate.setDate(candidate.getDate() + 1)
  }
  return null
}

export async function fetchHolidayYear(year) {
  const urls = [
    `https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/${year}.json`,
    `https://cdn.jsdelivr.net/gh/NateScarlet/holiday-cn@master/${year}.json`,
    `https://api.github.com/repos/NateScarlet/holiday-cn/contents/${year}.json`,
  ]
  let lastError = '网络不可用'
  let notFound = 0
  for (const url of urls) {
    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), 6000)
    try {
      const response = await fetch(url, { signal: controller.signal, cache: 'no-store' })
      if (response.status === 404) {
        notFound++
        continue
      }
      if (!response.ok) throw new Error(`HTTP ${response.status}`)
      const text = await response.text()
      if (text.length > 512000) throw new Error('数据文件过大')
      let value = JSON.parse(text)
      if (url.includes('api.github.com')) {
        if (value.encoding !== 'base64' || typeof value.content !== 'string') throw new Error('数据下载格式无效')
        value = JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(value.content.replace(/\s/g, '')), c => c.charCodeAt(0))))
      }
      const parsed = parseHolidayYear(value, year)
      if (!parsed.papers.length || !parsed.days.length) return null
      return { ...parsed, updatedAt: new Date().toISOString() }
    } catch (error) {
      lastError = error?.name === 'AbortError' ? '连接超时' : error?.message || String(error)
    } finally {
      clearTimeout(timer)
    }
  }
  if (notFound === urls.length) return null
  throw new Error(lastError)
}
