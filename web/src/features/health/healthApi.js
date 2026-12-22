import { request } from '../../api/http.js'

export const listMedications = signal => request('/health/medications', { signal, cache: 'no-store' })

export const unlockHealth = passcode => request('/health/unlock', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ passcode }),
})

export const saveMedication = (id, draft) => request(`/health/medications/${encodeURIComponent(id)}`, {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json', 'X-Blog-Health': '1' },
  body: JSON.stringify(draft),
})

export const deleteMedication = (id, revision) => request(
  `/health/medications/${encodeURIComponent(id)}?revision=${encodeURIComponent(revision)}`, {
    method: 'DELETE', headers: { 'X-Blog-Health': '1' },
  },
)
