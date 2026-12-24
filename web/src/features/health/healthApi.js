import { apiUrl, request } from '../../api/http.js'

export const listMedications = signal => request('/health/medications', { signal, cache: 'no-store' })
export const readHealthStatus = signal => request('/health/status', { signal, cache: 'no-store' })
export const listMedicineChoices = signal => request('/health/medicines', { signal, cache: 'no-store' })
export const medicineAttachmentUrl = (id, kind) => apiUrl(`/health/medicines/${encodeURIComponent(id)}/attachments/${kind}`)

export const unlockHealth = passcode => request('/health/unlock', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ passcode }),
})

const saveRecord = (kind, id, draft) => request(`/health/${kind}/${encodeURIComponent(id)}`, {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json', 'X-Blog-Health': '1' },
  body: JSON.stringify(draft),
})

const deleteRecord = (kind, id, revision) => request(
  `/health/${kind}/${encodeURIComponent(id)}?revision=${encodeURIComponent(revision)}`, {
    method: 'DELETE', headers: { 'X-Blog-Health': '1' },
  },
)

export const saveMedication = (id, draft) => saveRecord('medications', id, draft)
export const deleteMedication = (id, revision) => deleteRecord('medications', id, revision)
export const saveAbnormality = (id, draft) => saveRecord('abnormalities', id, draft)
export const deleteAbnormality = (id, revision) => deleteRecord('abnormalities', id, revision)
export const saveMeasurement = (id, draft) => saveRecord('measurements', id, draft)
export const deleteMeasurement = (id, revision) => deleteRecord('measurements', id, revision)
