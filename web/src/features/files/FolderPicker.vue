<script setup>
import { ChevronRight, Folder } from '@lucide/vue'
import { ElButton } from 'element-plus'
import { computed, ref, watch } from 'vue'
import { adminFilesApi } from './adminFilesApi'

defineProps({ disabled: Boolean, excludedFolderId: String })
const model = defineModel({ type: String, default: null })
const emit = defineEmits(['ready', 'error'])
const trail = ref([{ id: null, name: '根目录' }])
const children = ref([])
const loading = ref(false)
const errorMessage = ref('')
const reload = ref(0)
const current = computed(() => trail.value.at(-1))

function browse(folder, index) {
  emit('ready', false)
  trail.value = index === undefined ? [...trail.value, folder] : trail.value.slice(0, index + 1)
  model.value = folder.id
}

watch([current, reload], async ([folder], _oldValue, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  errorMessage.value = ''
  emit('ready', false)
  try {
    const response = await adminFilesApi.folders(folder.id, controller.signal)
    if (controller.signal.aborted) return
    children.value = response
    emit('ready', true)
  } catch (error) {
    if (controller.signal.aborted) return
    errorMessage.value = error.message || '读取目录失败'
    emit('error', error)
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <div class="folder-picker">
    <p>目标文件夹</p>
    <nav aria-label="目标文件夹路径">
      <ol>
        <li v-for="(folder, index) in trail" :key="folder.id ?? 'root'">
          <ChevronRight v-if="index" :size="13" aria-hidden="true" />
          <button v-if="index < trail.length - 1" type="button" :disabled="disabled" @click="browse(folder, index)">
            {{ folder.name }}
          </button>
          <span v-else aria-current="location">{{ folder.name }}</span>
        </li>
      </ol>
    </nav>
    <p v-if="loading" role="status">正在读取文件夹…</p>
    <div v-else-if="errorMessage">
      <p role="alert">{{ errorMessage }}</p>
      <ElButton size="small" :disabled="disabled" @click="reload += 1">重试</ElButton>
    </div>
    <ul v-else-if="children.length" class="folder-options">
      <li v-for="folder in children" :key="folder.id">
        <button type="button" :disabled="disabled || folder.id === excludedFolderId" @click="browse(folder)">
          <Folder :size="16" aria-hidden="true" /> {{ folder.name }}
          <small v-if="folder.id === excludedFolderId">正在移动</small>
        </button>
      </li>
    </ul>
    <p v-else class="folder-empty">当前文件夹没有子文件夹。</p>
  </div>
</template>

<style scoped>
.folder-picker { display: grid; gap: 8px; width: 100%; min-width: 0; }
.folder-picker ol, .folder-options { list-style: none; margin: 0; padding: 0; }
.folder-picker ol, .folder-picker ol li { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.folder-picker ol li { min-width: 0; }
.folder-picker ol button, .folder-options button {
  border: 0;
  padding: 0;
  background: transparent;
  color: var(--color-accent);
  font: inherit;
  cursor: pointer;
  overflow-wrap: anywhere;
}
.folder-picker ol button:hover { text-decoration: underline; }
.folder-picker button:disabled { cursor: default; opacity: .65; }
.folder-options { max-height: 36dvh; overflow-y: auto; border: 1px solid var(--color-border); border-radius: 6px; }
.folder-options button {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 38px;
  width: 100%;
  padding: 5px 9px;
  text-align: left;
}
.folder-options button:hover:not(:disabled) { background: var(--color-accent-soft); }
.folder-options svg { flex-shrink: 0; }
.folder-empty { color: var(--color-muted); }
</style>
