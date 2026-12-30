import { request } from '../../api/http.js'
import { adminSession } from '../admin/adminSession.js'

const STEAM_HEADER = { 'X-Blog-Steam': '1' }

export const unlockSteam = passcode => request('/steam/unlock', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ passcode }),
})

export const readSteamAccount = signal => request('/steam/account', {
  signal,
  cache: 'no-store',
})

export const refreshSteamAccount = () => request('/steam/account/refresh', {
  method: 'POST',
  headers: STEAM_HEADER,
})

export const searchSteamGames = (query, region, signal) => {
  const params = new URLSearchParams()
  params.set('q', query)
  if (region) params.set('region', region)
  return request(`/steam/search?${params.toString()}`, {
    signal,
    cache: 'no-store',
  })
}

export const readSteamFeatured = (region, refresh = false, signal) => {
  const params = new URLSearchParams()
  if (region) params.set('region', region)
  if (refresh) params.set('refresh', 'true')
  const suffix = params.toString() ? `?${params.toString()}` : ''
  return request(`/steam/featured${suffix}`, {
    signal,
    cache: 'no-store',
  })
}

export const readSteamAppDetail = (appId, region, signal) => {
  const params = new URLSearchParams()
  if (region) params.set('region', region)
  const suffix = params.toString() ? `?${params.toString()}` : ''
  return request(`/steam/apps/${appId}${suffix}`, {
    signal,
    cache: 'no-store',
  })
}

export const listSteamWatchlist = signal => request('/steam/watchlist', {
  signal,
  cache: 'no-store',
})

export const addSteamWatchlist = payload => request('/steam/watchlist', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', ...STEAM_HEADER },
  body: JSON.stringify(payload),
})

export const updateSteamWatchlist = (appId, payload) => request(`/steam/watchlist/${appId}`, {
  method: 'PATCH',
  headers: { 'Content-Type': 'application/json', ...STEAM_HEADER },
  body: JSON.stringify(payload),
})

export const removeSteamWatchlist = appId => request(`/steam/watchlist/${appId}`, {
  method: 'DELETE',
  headers: STEAM_HEADER,
})

export const refreshSteamWatchlist = () => request('/steam/watchlist/refresh', {
  method: 'POST',
  headers: STEAM_HEADER,
})

export const readAdminSteamConfig = () => adminSession.request('/admin/steam/config', {
  cache: 'no-store',
})

export const saveAdminSteamConfig = draft => adminSession.request('/admin/steam/config', {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(draft),
})

export const testAdminSteamConnection = () => adminSession.request('/admin/steam/test', {
  method: 'POST',
})
