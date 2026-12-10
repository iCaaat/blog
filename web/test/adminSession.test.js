import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError } from '../src/api/http.js'
import { createAdminSession } from '../src/features/admin/adminSession.js'

const first = { accessToken: 'access-one', refreshToken: 'refresh-one', role: 'ROLE_ADMIN' }
const next = { accessToken: 'access-two', refreshToken: 'refresh-two', role: 'ROLE_ADMIN' }

test('concurrent authenticated requests share one refresh and store the rotated token', async () => {
  const storage = new Map()
  let refreshCalls = 0
  const auth = createAdminSession(async (path, options) => {
    if (path.endsWith('/login')) return first
    if (path.endsWith('/me')) return { username: 'test-admin', role: 'ROLE_ADMIN' }
    if (path.endsWith('/refresh')) {
      refreshCalls += 1
      await Promise.resolve()
      return next
    }
    if (options.token === first.accessToken) throw new ApiError(401)
    return options.token
  }, {
    getItem: (key) => storage.get(key),
    setItem: (key, value) => storage.set(key, value),
    removeItem: (key) => storage.delete(key),
  })

  await auth.login('test-admin', 'fixture-password')
  const results = await Promise.all([
    auth.request('/api/admin/example'),
    auth.request('/api/admin/another'),
  ])

  assert.deepEqual(results, [next.accessToken, next.accessToken])
  assert.equal(refreshCalls, 1)
  assert.deepEqual([...storage.values()], [next.refreshToken])
})
