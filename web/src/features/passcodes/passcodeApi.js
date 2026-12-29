import { adminSession } from '../admin/adminSession.js'

const path = scope => `/admin/passcodes/${encodeURIComponent(scope)}`
const json = (method, data) => ({
  method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data),
})

export const listPasscodes = scope => adminSession.request(path(scope))
export const createPasscode = (scope, draft) => adminSession.request(path(scope), json('POST', draft))
export const updateValidity = (scope, id, validityHours) => adminSession.request(
  `${path(scope)}/${encodeURIComponent(id)}/validity`, json('PATCH', { validityHours }),
)
export const deletePasscode = (scope, id) => adminSession.request(
  `${path(scope)}/${encodeURIComponent(id)}`, { method: 'DELETE' },
)

export const readTodoSyncStatus = () => adminSession.request('/admin/todo/sync-token')
export const rotateTodoSyncToken = () => adminSession.request('/admin/todo/sync-token/rotate', { method: 'POST' })
export const revokeTodoSyncToken = () => adminSession.request('/admin/todo/sync-token', { method: 'DELETE' })
