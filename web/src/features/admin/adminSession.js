import { ApiError, request } from '../../api/http.js'

const STORAGE_KEY = 'blog.admin.refreshToken'
const defaultStorage = typeof sessionStorage === 'undefined'
  ? { getItem: () => null, setItem: () => {}, removeItem: () => {} }
  : sessionStorage

function withCookieLock(operation) {
  return globalThis.navigator?.locks
    ? navigator.locks.request('blog.admin.refresh-cookie', operation)
    : operation()
}

export function createAdminSession(send = request, storage = defaultStorage) {
  let accessToken = null
  let refreshPromise = null

  function save(tokens) {
    accessToken = tokens.accessToken
    if (tokens.refreshToken) storage.setItem(STORAGE_KEY, tokens.refreshToken)
    else storage.removeItem(STORAGE_KEY)
    return tokens
  }

  async function refresh() {
    if (!refreshPromise) {
      const token = storage.getItem(STORAGE_KEY)
      const rotate = () => sessionRequest('/auth/refresh', token)
      refreshPromise = (token ? rotate() : withCookieLock(rotate)).then(save).catch((error) => {
        if (error.status === 401 || error.status === 403) clear()
        throw error
      }).finally(() => { refreshPromise = null })
    }
    return refreshPromise
  }

  function sessionRequest(path, refreshToken, token) {
    return send(path, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(refreshToken ? {} : { 'X-Blog-Session': '1' }),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify(refreshToken ? { refreshToken } : {}),
    })
  }

  async function restore() {
    if (accessToken) return accessToken
    try {
      return (await refresh()).accessToken
    } catch (error) {
      if (error.status === 401 || error.status === 403) return null
      throw error
    }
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
    async login(username, password, remember = false) {
      return withCookieLock(async () => save(await send('/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password, remember }),
      })))
    },
    async changePassword(currentPassword, newPassword) {
      await authenticatedRequest('/auth/password', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ currentPassword, newPassword }),
      })
      clear()
    },
    async logout() {
      try {
        if (!await restore()) return
        const revoke = () => {
          const token = storage.getItem(STORAGE_KEY)
          const operation = () => sessionRequest('/auth/logout', token, accessToken)
          return token ? operation() : withCookieLock(operation)
        }
        try {
          await revoke()
        } catch (error) {
          if (error.status !== 401) throw error
          await refresh()
          await revoke()
        }
      } finally { clear() }
    },
    restore,
    request: authenticatedRequest,
    get accessToken() { return accessToken },
    clear,
  }
}

export const adminSession = createAdminSession()
