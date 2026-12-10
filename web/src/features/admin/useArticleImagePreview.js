import { computed, onScopeDispose, reactive, watch } from 'vue'
import { articleImageIds } from '../blog/markdown.js'
import { adminFilesApi } from '../files/adminFilesApi.js'

export function useArticleImagePreview(source) {
  const images = reactive(new Map())
  const requests = new Map()
  const ids = computed(() => articleImageIds(source()))
  const loading = computed(() => [...images.values()].some((entry) => entry.loading))
  const failed = computed(() => [...images.values()].some((entry) => entry.failed))

  function remove(id) {
    requests.get(id)?.abort()
    requests.delete(id)
    const url = images.get(id)?.url
    if (url) URL.revokeObjectURL(url)
    images.delete(id)
  }

  async function load(id) {
    const request = new AbortController()
    requests.set(id, request)
    images.set(id, { loading: true })
    try {
      const blob = await adminFilesApi.preview(id, request.signal)
      if (!request.signal.aborted) images.set(id, { url: URL.createObjectURL(blob) })
    } catch {
      if (!request.signal.aborted) images.set(id, { failed: true })
    } finally {
      if (!request.signal.aborted) requests.delete(id)
    }
  }

  watch(ids, (current) => {
    const active = new Set(current)
    for (const id of images.keys()) if (!active.has(id)) remove(id)
    for (const id of active) if (!images.has(id)) load(id)
  }, { immediate: true })

  onScopeDispose(() => {
    for (const id of images.keys()) remove(id)
  })

  return {
    loading, failed,
    resolve: (id) => images.get(id)?.url,
    retry() {
      for (const [id, image] of images) if (image.failed) load(id)
    },
  }
}
