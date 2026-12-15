import { request } from '../../api/http.js'
import { adminSession } from '../admin/adminSession.js'

const adminPath = '/admin/resources'

function write(path, method, data, options = {}) {
  return adminSession.request(path, {
    ...options,
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data),
  })
}

export const fetchResources = (signal) => request('/resources', { signal })

export const adminResources = {
  list: (signal) => adminSession.request(adminPath, { signal }),
  icon: (id, signal) => adminSession.request(`${adminPath}/${id}/icon`, { responseType: 'blob', signal }),
  websiteIcon: (url, signal) => write(`${adminPath}/website-icon`, 'POST', { url }, { responseType: 'blob', signal }),
  save: (id, fields) => id
    ? write(`${adminPath}/${id}`, 'PUT', fields)
    : write(adminPath, 'POST', fields),
  setVisible: (id, visible) => write(`${adminPath}/${id}/visibility`, 'PATCH', { visible }),
  setAllVisible: (visible) => write(`${adminPath}/visibility`, 'PATCH', { visible }),
  publish: (items) => write(`${adminPath}/publish`, 'POST', { items }),
  remove: (id) => adminSession.request(`${adminPath}/${id}`, { method: 'DELETE' }),
}
