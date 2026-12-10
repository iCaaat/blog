import { ApiError, request } from '../../api/http.js'

const STORAGE_KEY = 'blog.admin.refreshToken'
const defaultStorage = typeof sessionStorage === 'undefined'
  ? { getItem: () => null, setItem: () => {}, removeItem: () => {} }
  : sessionStorage

export function createAdminSession(send = request, storage = defaultStorage) {
  let accessToken = null
  let refreshPromise = null

  function save(tokens) {
    accessToken = tokens.accessToken
    storage.setItem(STORAGE_KEY, tokens.refreshToken)
    return tokens
  }

  async function refresh() {
    if (!refreshPromise) {
      const token = storage.getItem(STORAGE_KEY)
      if (!token) throw new ApiError(401, '请先登录')
      refreshPromise = send('/auth/refresh', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: token }),
      }).then(save).catch((error) => {
        if (error.status === 401 || error.status === 403) clear()
        throw error
      }).finally(() => { refreshPromise = null })
    }
    return refreshPromise
  }

  function clear() {
    accessToken = null
    storage.removeItem(STORAGE_KEY)
  }

  async function authenticatedRequest(path, options = {}, retry = true) {
    const token = accessToken
    try {
      return await send(path, {
        ...options,
        token,
        headers: { ...options.headers, ...(token ? { Authorization: `Bearer ${token}` } : {}) },
      })
    } catch (error) {
      if (!(error instanceof ApiError) || error.status !== 401 || !retry) throw error
      if (token === accessToken || !accessToken) await refresh()
      return send(path, {
        ...options,
        token: accessToken,
        headers: { ...options.headers, Authorization: `Bearer ${accessToken}` },
      })
    }
  }

  return {
    async login(username, password) {
      return save(await send('/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password }),
      }))
    },
    async logout() {
      try {
        if (storage.getItem(STORAGE_KEY)) {
          await this.restore()
          // Refresh before retrying so logout revokes the replacement token.
          const revoke = () => send('/auth/logout', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${accessToken}` },
            body: JSON.stringify({ refreshToken: storage.getItem(STORAGE_KEY) }),
          })
          try {
            await revoke()
          } catch (error) {
            if (error.status !== 401) throw error
            await refresh()
            await revoke()
          }
        }
      } finally { clear() }
    },
    async restore() {
      if (accessToken) return accessToken
      if (!storage.getItem(STORAGE_KEY)) return null
      return (await refresh()).accessToken
    },
    request: authenticatedRequest,
    get accessToken() { return accessToken },
    clear,
  }
}

export const adminSession = createAdminSession()
