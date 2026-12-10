import { adminSession } from './adminSession.js'

const base = '/admin/posts'

export function listAdminPosts({ page, status, category, signal }) {
  const params = new URLSearchParams({ page })
  if (status) params.set('status', status)
  if (category) params.set('category', category)
  return adminSession.request(`${base}?${params}`, { signal })
}

export function getAdminPost(id, signal) {
  return adminSession.request(`${base}/${encodeURIComponent(id)}`, { signal })
}

export function saveAdminPost(id, article) {
  return adminSession.request(id ? `${base}/${encodeURIComponent(id)}` : base, {
    method: id ? 'PUT' : 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(article),
  })
}

export function setPublication(id, published) {
  return adminSession.request(`${base}/${encodeURIComponent(id)}/${published ? 'publish' : 'unpublish'}`, {
    method: 'POST',
  })
}
