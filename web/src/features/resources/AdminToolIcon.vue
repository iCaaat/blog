<script setup>
import { ref, watch } from 'vue'
import { adminResources } from './resourcesApi.js'
import ToolIcon from './ToolIcon.vue'

const props = defineProps({ item: { type: Object, required: true } })
const src = ref('')

watch(() => props.item, async (item, _, onCleanup) => {
  src.value = ''
  const installer = item.installer
  if (!item.hasCustomIcon && !(installer?.visibility === 'PUBLIC' && /\.exe$/i.test(installer.name))) return
  const request = new AbortController()
  let url
  onCleanup(() => {
    request.abort()
    if (url) URL.revokeObjectURL(url)
  })
  try {
    const icon = await adminResources.icon(item.id, request.signal)
    if (!request.signal.aborted) src.value = url = URL.createObjectURL(icon)
  } catch {
    // ToolIcon keeps its default icon available on request failure.
  }
}, { immediate: true })
</script>

<template>
  <ToolIcon :src="src" :software="item.type === 'SOFTWARE'" />
</template>
