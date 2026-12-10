import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError, request } from '../src/api/http.js'
import { createAdminSession } from '../src/features/admin/adminSession.js'

test('a multipart upload reports progress and resends the file with the refreshed session', async (context) => {
  const requests = []
  context.mock.method(globalThis, 'fetch', async (url) => {
    assert.equal(url, '/api/auth/refresh')
    return Response.json({ accessToken: 'renewed', refreshToken: 'rotated' })
  })
  const originalXhr = globalThis.XMLHttpRequest
  globalThis.XMLHttpRequest = class {
    upload = {}
    headers = {}
    open(method, url) { Object.assign(this, { method, url }) }
    setRequestHeader(name, value) { this.headers[name] = value }
    send(body) {
      requests.push({ method: this.method, url: this.url, headers: this.headers, body })
      this.upload.onprogress({ lengthComputable: true, loaded: 1, total: 2 })
      this.status = this.headers.Authorization === 'Bearer renewed' ? 201 : 401
      this.responseText = this.status === 201 ? '{"id":"file-id"}' : '{}'
      this.onload()
    }
  }
  context.after(() => {
    if (originalXhr) globalThis.XMLHttpRequest = originalXhr
    else delete globalThis.XMLHttpRequest
  })
  const storage = { getItem: () => 'existing', setItem() {}, removeItem() {} }
  const session = createAdminSession(request, storage)
  const body = new FormData()
  body.append('file', new Blob(['ok']), 'note.txt')
  const progress = []

  const file = await session.request('/admin/files', {
    method: 'POST', body, onUploadProgress: (percent) => progress.push(percent),
  })

  assert.deepEqual(file, { id: 'file-id' })
  assert.deepEqual(progress, [50, 50])
  assert.equal(requests.length, 2)
  assert.equal(requests[1].url, '/api/admin/files')
  assert.equal(requests[1].method, 'POST')
  assert.equal(requests[1].body.get('file').name, 'note.txt')
  assert.equal(requests[1].headers['Content-Type'], undefined)
})

test('binary responses preserve file data and still decode JSON error details', async (context) => {
  context.mock.method(globalThis, 'fetch', async (url) => url.endsWith('/preview')
    ? new Response('image data', { headers: { 'Content-Type': 'image/png' } })
    : Response.json({ detail: '文件不存在' }, { status: 404 }))

  const preview = await request('/admin/files/example/preview', { responseType: 'blob' })
  assert.equal(preview.type, 'image/png')
  assert.equal(await preview.text(), 'image data')
  await assert.rejects(request('/admin/files/example/download', { responseType: 'blob' }), {
    name: 'ApiError', status: 404, message: '文件不存在',
  })
})
