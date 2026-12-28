export const defaultCity = { city: '深圳', latitude: 22.5431, longitude: 114.0579 }
export const presetCities = [
  { city: '长沙', region: '湖南省 · 中国', latitude: 28.22821, longitude: 112.93881 },
  { city: '深圳', region: '广东省 · 中国', latitude: 22.5431, longitude: 114.0579 },
  { city: '衡阳', region: '湖南省 · 中国', latitude: 26.89324, longitude: 112.57195 },
  { city: '娄底', region: '湖南省 · 中国', latitude: 27.72814, longitude: 112.00849 },
  { city: '醴陵', region: '湖南省 · 中国', latitude: 27.64615, longitude: 113.49708 },
]
const preference = 'blog.diary.weatherCity'

export function preferredCity() {
  try {
    const saved = JSON.parse(localStorage.getItem(preference))
    if (saved?.city && Number.isFinite(saved.latitude) && Number.isFinite(saved.longitude)) return saved
  } catch {}
  return defaultCity
}

export function rememberCity(place) {
  try { localStorage.setItem(preference, JSON.stringify(place)) } catch {}
}

const conditions = [
  [[0], '晴'], [[1], '大部晴朗'], [[2], '多云'], [[3], '阴'], [[45, 48], '雾'],
  [[51, 53, 55], '毛毛雨'], [[56, 57, 66, 67], '冻雨'],
  [[61], '小雨'], [[63], '中雨'], [[65], '大雨'], [[71], '小雪'], [[73], '中雪'],
  [[75], '大雪'], [[77], '雪粒'], [[80, 81, 82], '阵雨'], [[85, 86], '阵雪'],
  [[95], '雷雨'], [[96, 99], '雷雨伴冰雹'],
]

export function describeCode(code) {
  return conditions.find(([codes]) => codes.includes(code))?.[1] ?? '未知天气'
}

// Third-party calls are deliberately isolated from the blog's authenticated client.
async function openMeteo(endpoint, params, signal) {
  const url = new URL(endpoint)
  url.search = new URLSearchParams(params)
  const response = await fetch(url, {
    signal: AbortSignal.any([signal, AbortSignal.timeout(9000)]),
    credentials: 'omit', referrerPolicy: 'no-referrer',
  })
  if (!response.ok) throw new Error('天气服务暂不可用')
  return response.json()
}

export async function findCities(name, signal) {
  const data = await openMeteo('https://geocoding-api.open-meteo.com/v1/search',
    { name, count: 8, language: 'zh' }, signal)
  return (data.results || [])
    .filter(({ name, latitude, longitude }) => name && Number.isFinite(latitude) && Number.isFinite(longitude))
    .map(({ name, admin1, country, latitude, longitude }) => ({
      city: name, latitude: Number(latitude.toFixed(5)), longitude: Number(longitude.toFixed(5)),
      region: [admin1, country].filter(Boolean).join(' · '),
    }))
}

export async function lookupWeather(place, date, today, signal) {
  const offset = (Date.parse(date) - Date.parse(today)) / 86400000
  if (date < '1940-01-01' || offset > 15) throw new RangeError('该日期超出可查询范围')
  const archive = offset < -7
  const params = {
    latitude: place.latitude, longitude: place.longitude,
    start_date: date, end_date: date, timezone: 'auto',
    daily: 'weather_code,temperature_2m_min,temperature_2m_max',
  }
  if (offset === 0) params.current = 'temperature_2m,weather_code,relative_humidity_2m,wind_speed_10m'
  const { daily, current } = await openMeteo(archive
    ? 'https://archive-api.open-meteo.com/v1/archive'
    : 'https://api.open-meteo.com/v1/forecast', params, signal)
  const lowTemp = daily?.temperature_2m_min?.[0]
  const highTemp = daily?.temperature_2m_max?.[0]
  const weatherCode = daily?.weather_code?.[0]
  if (daily?.time?.[0] !== date || ![lowTemp, highTemp, weatherCode].every(Number.isFinite) || lowTemp > highTemp) {
    throw new Error('暂无当天数据')
  }
  const hasCurrent = current?.time?.slice(0, 10) === date &&
    [current.temperature_2m, current.weather_code, current.relative_humidity_2m, current.wind_speed_10m].every(Number.isFinite)
  return {
    snapshot: {
      city: place.city, latitude: place.latitude, longitude: place.longitude,
      lowTemp, highTemp, weatherCode, description: describeCode(weatherCode),
      source: archive ? 'archive' : 'forecast',
    },
    current: hasCurrent ? current : null,
  }
}
