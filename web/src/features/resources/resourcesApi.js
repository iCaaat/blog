import { request } from '../../api/http.js'
import { adminSession } from '../admin/adminSession.js'

const adminPath = '/admin/resources'

function write(path, method, data) {
  return adminSession.request(path, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data),
  })
}

export const fetchResources = (signal) => request('/resources', { signal })

export const adminResources = {
  list: (signal) => adminSession.request(adminPath, { signal }),
  save: (id, fields) => id
    ? write(`${adminPath}/${id}`, 'PUT', fields)
    : write(adminPath, 'POST', fields),
  setVisible: (id, visible) => write(`${adminPath}/${id}/visibility`, 'PATCH', { visible }),
}
