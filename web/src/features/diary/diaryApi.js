import { request } from '../../api/http.js'
import { adminSession } from '../admin/adminSession.js'

const base = '/admin/diary'

export const listPublished = signal => request('/diary', { signal })
export const readPublished = (date, signal) => request(`/diary/${encodeURIComponent(date)}`, { signal })
export const unlockDiary = passcode => request('/diary/unlock', {
  method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ passcode }),
})
export const listPasscodes = () => adminSession.request('/admin/diary-passcodes')
export const createPasscode = draft => adminSession.request('/admin/diary-passcodes', {
  method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(draft),
})
export const deletePasscode = id => adminSession.request(`/admin/diary-passcodes/${encodeURIComponent(id)}`, { method: 'DELETE' })
export const listDiaries = signal => adminSession.request(base, { signal })
export const readDiary = (date, signal) => adminSession.request(`${base}/${encodeURIComponent(date)}`, { signal })

export function saveDiary(date, draft) {
  return adminSession.request(`${base}/${encodeURIComponent(date)}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(draft),
  })
}

export function changePublication({ date, revision }, publish) {
  const action = publish ? 'publish' : 'unpublish'
  return adminSession.request(`${base}/${encodeURIComponent(date)}/${action}?revision=${revision}`, { method: 'POST' })
}

export function saveNote(date, id, draft) {
  return adminSession.request(`${base}/${encodeURIComponent(date)}/notes/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(draft),
  })
}

export function withdrawNote(date, { id, revision }) {
  return adminSession.request(`${base}/${encodeURIComponent(date)}/notes/${id}/unpublish?revision=${revision}`, { method: 'POST' })
}

export function deleteDraft(date, { id, revision }) {
  return adminSession.request(`${base}/${encodeURIComponent(date)}/notes/${id}?revision=${revision}`, { method: 'DELETE' })
}

export function saveWeather(date, weather) {
  return adminSession.request(`${base}/${encodeURIComponent(date)}/weather`, {
    method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(weather),
  })
}

export function clearWeather(date, version) {
  return adminSession.request(`${base}/${encodeURIComponent(date)}/weather?version=${encodeURIComponent(version)}`, { method: 'DELETE' })
}
