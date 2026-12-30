export const STEAM_REGIONS = [
  { code: 'CN', label: '国区', currency: 'CNY', symbol: '¥' },
  { code: 'HK', label: '港区', currency: 'HKD', symbol: 'HK$' },
  { code: 'US', label: '美区', currency: 'USD', symbol: '$' },
  { code: 'JP', label: '日区', currency: 'JPY', symbol: '¥' },
  { code: 'GB', label: '英区', currency: 'GBP', symbol: '£' },
  { code: 'DE', label: '欧区', currency: 'EUR', symbol: '€' },
]

export const COMPARE_REGIONS = ['CN', 'HK', 'US', 'JP']

export function regionLabel(code) {
  const found = STEAM_REGIONS.find(item => item.code === String(code || '').toUpperCase())
  return found ? found.label : String(code || 'CN').toUpperCase()
}

export function regionSymbol(code) {
  const found = STEAM_REGIONS.find(item => item.code === String(code || '').toUpperCase())
  return found ? found.symbol : '¥'
}

export function parseSteamAppInput(raw) {
  const text = String(raw ?? '').trim()
  if (!text) return { type: 'empty', query: '', appId: null }

  const onlyDigits = /^(\d{1,12})$/.exec(text)
  if (onlyDigits) {
    const appId = Number(onlyDigits[1])
    if (Number.isInteger(appId) && appId > 0) {
      return { type: 'appId', query: text, appId }
    }
  }

  const storeUrl = /store\.steampowered\.com\/app\/(\d{1,12})/i.exec(text)
  if (storeUrl) {
    const appId = Number(storeUrl[1])
    if (Number.isInteger(appId) && appId > 0) {
      return { type: 'appId', query: text, appId }
    }
  }

  const steamUri = /steam:\/\/store\/(\d{1,12})/i.exec(text)
  if (steamUri) {
    const appId = Number(steamUri[1])
    if (Number.isInteger(appId) && appId > 0) {
      return { type: 'appId', query: text, appId }
    }
  }

  return { type: 'keyword', query: text, appId: null }
}

export function formatPriceCents(cents, currency = 'CNY') {
  if (cents === null || cents === undefined || Number.isNaN(Number(cents))) return ''
  const upper = String(currency || 'CNY').toUpperCase()
  const symbols = {
    CNY: '¥',
    HKD: 'HK$',
    USD: '$',
    JPY: '¥',
    GBP: '£',
    EUR: '€',
  }
  const symbol = symbols[upper] ?? `${upper} `
  const num = Number(cents)
  if (upper === 'JPY') return `${symbol}${Math.trunc(num / 100)}`
  return `${symbol}${(num / 100).toFixed(2)}`
}

export function parseAmountToCents(raw) {
  const text = String(raw ?? '').trim()
  if (!text) return null
  if (!/^\d+(?:\.\d{1,2})?$/.test(text)) return NaN
  const value = Number(text)
  if (!Number.isFinite(value) || value < 0) return NaN
  return Math.round(value * 100)
}

export function centsToAmountInput(cents) {
  if (cents === null || cents === undefined || Number.isNaN(Number(cents))) return ''
  const num = Number(cents) / 100
  return Number.isInteger(num) ? String(num) : num.toFixed(2)
}

export function formatPlaytimeHours(minutes) {
  const value = Number(minutes ?? 0)
  if (!Number.isFinite(value) || value <= 0) return '0 小时'
  const hours = value / 60
  if (hours < 1) return `${Math.round(value)} 分钟`
  return `${hours >= 100 ? Math.round(hours) : hours.toFixed(1)} 小时`
}

export function formatDateTimeShort(iso) {
  if (!iso) return ''
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  const pad = n => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function filterAndSortWatchlist(items, { filter = 'all', sort = 'newest', keyword = '' } = {}) {
  const q = String(keyword || '').trim().toLowerCase()
  const list = Array.isArray(items) ? items : []

  const filtered = list.filter(item => {
    if (filter === 'discount' && !(item.discountPercent > 0)) return false
    if (filter === 'target' && !item.targetReached) return false
    if (filter === 'unowned' && item.owned) return false
    if (q) {
      const nameHit = String(item.name || '').toLowerCase().includes(q)
      const noteHit = String(item.note || '').toLowerCase().includes(q)
      const idHit = String(item.appId || '').includes(q)
      if (!nameHit && !noteHit && !idHit) return false
    }
    return true
  })

  const copy = [...filtered]
  if (sort === 'discount') {
    copy.sort((a, b) => (b.discountPercent || 0) - (a.discountPercent || 0)
      || (a.finalCents ?? Number.MAX_SAFE_INTEGER) - (b.finalCents ?? Number.MAX_SAFE_INTEGER))
  } else if (sort === 'price-asc') {
    copy.sort((a, b) => (a.finalCents ?? Number.MAX_SAFE_INTEGER) - (b.finalCents ?? Number.MAX_SAFE_INTEGER))
  } else if (sort === 'price-desc') {
    copy.sort((a, b) => (b.finalCents ?? -1) - (a.finalCents ?? -1))
  } else {
    copy.sort((a, b) => {
      const ta = a.createdAt ? new Date(a.createdAt).getTime() : 0
      const tb = b.createdAt ? new Date(b.createdAt).getTime() : 0
      return tb - ta || a.appId - b.appId
    })
  }
  return copy
}
