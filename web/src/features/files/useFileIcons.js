import { reactive, watch } from 'vue'
import { adminFilesApi } from './adminFilesApi.js'

export function useFileIcons(files) {
  const urls = reactive(new Map())

  watch(files, (records, _, onCleanup) => {
    const request = new AbortController()
    onCleanup(() => {
      request.abort()
      for (const url of urls.values()) URL.revokeObjectURL(url)
      urls.clear()
    })
    for (const file of records) {
      if (!file.iconUrl) continue
      adminFilesApi.icon(file.id, request.signal).then((blob) => {
        if (!request.signal.aborted) urls.set(file.id, URL.createObjectURL(blob))
      }).catch(() => {
        // Icons are optional. Missing icons and request failures keep the type icon visible.
      })
    }
  }, { immediate: true })

  return (file) => urls.get(file.id)
}
