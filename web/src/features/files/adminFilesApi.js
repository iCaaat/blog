import { apiUrl } from '../../api/http.js'
import { adminSession } from '../admin/adminSession.js'

const foldersPath = '/admin/file-folders'
const filesPath = '/admin/files'

function withQuery(path, values) {
  const query = new URLSearchParams(Object.entries(values).filter(([, value]) => value != null && value !== ''))
  return query.size ? `${path}?${query}` : path
}

function sendJson(path, method, data) {
  return adminSession.request(path, {
    method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data),
  })
}

export const adminFilesApi = {
  folders: (parentId, signal) => adminSession.request(withQuery(foldersPath, { parentId }), { signal }),
  folderPath: (id, signal) => adminSession.request(`${foldersPath}/${id}/path`, { signal }),
  list: ({ folderId, q, page }, signal) => adminSession.request(withQuery(filesPath, { folderId, q, page }), { signal }),
  createFolder: (parentId, name) => sendJson(foldersPath, 'POST', { parentId, name }),
  renameFolder: (id, name) => sendJson(`${foldersPath}/${id}/name`, 'PATCH', { name }),
  moveFolder: (id, parentId) => sendJson(`${foldersPath}/${id}/parent`, 'PATCH', { parentId }),
  removeFolder: (id) => adminSession.request(`${foldersPath}/${id}`, { method: 'DELETE' }),
  upload(file, folderId, onUploadProgress, purpose) {
    const body = new FormData()
    body.append('file', file)
    if (folderId) body.append('folderId', folderId)
    if (purpose) body.append('purpose', purpose)
    return adminSession.request(filesPath, { method: 'POST', body, onUploadProgress })
  },
  rename: (id, name) => sendJson(`${filesPath}/${id}/name`, 'PATCH', { name }),
  move: (id, folderId) => sendJson(`${filesPath}/${id}/folder`, 'PATCH', { folderId }),
  setVisibility: (id, visibility) => sendJson(`${filesPath}/${id}/visibility`, 'PATCH', { visibility }),
  remove: (id) => adminSession.request(`${filesPath}/${id}`, { method: 'DELETE' }),
  preview: (id, signal) => adminSession.request(`${filesPath}/${id}/preview`, { responseType: 'blob', signal }),
  icon: (id, signal) => adminSession.request(`${filesPath}/${id}/icon`, { responseType: 'blob', signal }),
  download: (id, signal) => adminSession.request(`${filesPath}/${id}/download`, { responseType: 'blob', signal }),
}

export function publicDownloadUrl(id) {
  return new URL(apiUrl(`/files/${id}/download`), window.location.href).href
}
