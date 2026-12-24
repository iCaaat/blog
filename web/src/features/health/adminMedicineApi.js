import { adminSession } from '../admin/adminSession.js'

const base = '/admin/health/medicines'
const path = id => `${base}/${encodeURIComponent(id)}`
const attachmentPath = (id, kind, revision) => `${path(id)}/attachments/${kind}?revision=${revision}`

export const listMedicines = signal => adminSession.request(base, { signal })
export const saveMedicine = (id, draft) => adminSession.request(path(id), {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(draft),
})
export function uploadMedicineAttachment(id, kind, revision, file, onUploadProgress) {
  const body = new FormData()
  body.append('file', file)
  return adminSession.request(attachmentPath(id, kind, revision), { method: 'POST', body, onUploadProgress })
}
export const removeMedicineAttachment = (id, kind, revision) => adminSession.request(
  attachmentPath(id, kind, revision), { method: 'DELETE' },
)
