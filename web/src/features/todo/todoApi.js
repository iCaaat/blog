import { request } from '../../api/http.js'

export const unlockTodo = passcode => request('/todo/unlock', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ passcode }),
})

export const readTodoSnapshot = signal => request('/todo/snapshot', {
  signal,
  cache: 'no-store',
})

export const saveTodoSnapshot = ({ schemaVersion = 1, baseVersion, data }) => request('/todo/snapshot', {
  method: 'PUT',
  headers: {
    'Content-Type': 'application/json',
    'X-Blog-Todo': '1',
  },
  body: JSON.stringify({ schemaVersion, baseVersion, data }),
})
