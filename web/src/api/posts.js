import { request } from './http.js'

export function fetchPosts({ page = 1, size = 10, category, signal } = {}) {
  const params = new URLSearchParams({ page, size })
  if (category) params.set('category', category)
  return request(`/posts?${params}`, { signal })
}

export function fetchPost(slug, signal) {
  return request(`/posts/${encodeURIComponent(slug)}`, { signal })
}

export function fetchPostCategories(signal) {
  return request('/post-categories', { signal })
}

export function fetchPostStats(signal) {
  return request('/post-stats', { signal })
}
