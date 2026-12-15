<script setup>
import { Download, Ellipsis, FolderInput, Globe, Link, Lock, Pencil, Trash2 } from '@lucide/vue'
import { ElPopover } from 'element-plus'
import { computed, ref } from 'vue'

const props = defineProps({
  name: { type: String, required: true },
  folder: Boolean,
  managed: Boolean,
  isPublic: Boolean,
  diaryImage: Boolean,
  disabled: Boolean,
})
const emit = defineEmits(['choose'])

const open = ref(false)
const actions = computed(() => [
  { id: 'download', label: '下载', icon: Download, fileOnly: true },
  { id: 'rename', label: '重命名', icon: Pencil },
  { id: 'move', label: '移动到…', icon: FolderInput },
  ...(props.managed && !props.folder && !props.diaryImage ? [
    { id: 'visibility', label: props.isPublic ? '转为私有' : '设为公开', icon: props.isPublic ? Lock : Globe },
    ...(props.isPublic ? [{ id: 'copy', label: '复制公开下载链接', icon: Link }] : []),
  ] : []),
  { id: 'remove', label: '删除', icon: Trash2 },
].filter((item) => !props.folder || !item.fileOnly))

function choose(id) {
  open.value = false
  emit('choose', id)
}
</script>

<template>
  <ElPopover
    v-model:visible="open"
    trigger="click"
    placement="bottom-end"
    :width="managed ? 177 : 154"
    :show-arrow="false"
    :persistent="false"
    popper-class="file-actions-popover"
  >
    <template #reference>
      <button
        class="file-actions-trigger"
        type="button"
        :aria-label="`${name} 的更多操作`"
        :aria-expanded="open"
        :disabled="disabled"
        @keydown.esc="open = false"
      >
        <Ellipsis :size="18" aria-hidden="true" />
      </button>
    </template>

    <div class="file-action-options">
      <p v-if="!managed">管理操作预览</p>
      <button v-for="action in actions" :key="action.id" type="button" :disabled="!managed || disabled" @click="choose(action.id)">
        <component :is="action.icon" :size="15" aria-hidden="true" />
        {{ action.label }}
      </button>
    </div>
  </ElPopover>
</template>

<style scoped>
.file-actions-trigger {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
}
.file-actions-trigger:hover, .file-actions-trigger[aria-expanded='true'] {
  border-color: var(--color-border);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
:global(.file-actions-popover.el-popper) {
  padding: 5px;
  border-color: var(--color-border);
  border-radius: 8px;
  background: var(--color-surface);
  color: var(--color-text);
}
.file-action-options p {
  margin: 0 2px 3px;
  padding: 4px 6px 6px;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-muted);
  font-size: 12px;
}
.file-action-options button {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 5px 8px;
  border: 0;
  background: transparent;
  color: var(--color-muted);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
}
.file-action-options button:hover:not(:disabled) { background: var(--color-accent-soft); color: var(--color-accent); }
.file-action-options button:disabled, .file-actions-trigger:disabled { cursor: not-allowed; }
</style>
