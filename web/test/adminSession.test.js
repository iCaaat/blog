import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError } from '../src/api/http.js'
import { createAdminSession } from '../src/features/admin/adminSession.js'

const first = { accessToken: 'access-one', refreshToken: 'refresh-one', role: 'ROLE_ADMIN' }
const next = { accessToken: 'access-two', refreshToken: 'refresh-two', role: 'ROLE_ADMIN' }

test('password change keeps the session on a wrong password and clears it on success', async () => {
  const storage = new Map()
  const auth = createAdminSession(async (path, options) => {
    if (path === '/auth/login') return first
    assert.equal(path, '/auth/password')
    assert.equal(options.headers.Authorization, 'Bearer access-one')
    const { currentPassword, newPassword } = JSON.parse(options.body)
    assert.equal(newPassword, 'replacement-fixture')
    if (currentPassword !== 'old-fixture') throw new ApiError(422)
  }, {
    getItem: key => storage.get(key),
    setItem: (key, value) => storage.set(key, value),
    removeItem: key => storage.delete(key),
  })
  await auth.login('writer', 'old-fixture')
  await assert.rejects(auth.changePassword('wrong', 'replacement-fixture'), { status: 422 })
  assert.equal(auth.accessToken, first.accessToken)
  assert.equal(storage.size, 1)
  await auth.changePassword('old-fixture', 'replacement-fixture')
  assert.equal(auth.accessToken, null)
  assert.equal(storage.size, 0)
})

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

test('remembered login restores in a new tab and logs out through the cookie', async () => {
  const requests = []
  const send = async (path, options) => {
    requests.push({ path, ...options })
    return { accessToken: 'cookie-access' }
  }
  const emptyStorage = { getItem: () => null, setItem: () => assert.fail('unexpected token storage'), removeItem() {} }
  await createAdminSession(send, emptyStorage).login('admin', 'test-password', true)
  assert.equal(JSON.parse(requests[0].body).remember, true)
  const reopened = createAdminSession(send, emptyStorage)
  assert.equal(await reopened.restore(), 'cookie-access')
  assert.deepEqual(JSON.parse(requests[1].body), {})
  assert.equal(requests[1].headers['X-Blog-Session'], '1')
  await reopened.logout()
  assert.equal(requests[2].path, '/auth/logout')
  assert.equal(requests[2].headers.Authorization, 'Bearer cookie-access')
  assert.deepEqual(JSON.parse(requests[2].body), {})
})
