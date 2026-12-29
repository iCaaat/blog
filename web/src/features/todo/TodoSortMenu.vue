<script setup>
import { ref } from 'vue'
import { ArrowUpDown } from '@lucide/vue'
import { ElPopover } from 'element-plus'
import { TASK_SORT_OPTIONS } from './taskSorting.js'

defineProps({
  label: { type: String, default: '排序' },
  disabled: Boolean,
})
const emit = defineEmits(['sort'])
const open = ref(false)

function pick(mode) {
  open.value = false
  emit('sort', mode)
}
</script>

<template>
  <ElPopover v-model:visible="open" trigger="click" placement="bottom-end" :width="196" :disabled="disabled">
    <template #reference>
      <button type="button" class="sort-trigger" :title="label" :aria-label="label" :disabled="disabled" @click.stop>
        <ArrowUpDown :size="14" :stroke-width="1.8" aria-hidden="true" />
      </button>
    </template>
    <div class="sort-menu" role="menu" :aria-label="label" @keydown.esc="open = false">
      <button v-for="option in TASK_SORT_OPTIONS" :key="option.value" type="button" role="menuitem"
        @click="pick(option.value)">
        {{ option.label }}
      </button>
    </div>
  </ElPopover>
</template>

<style scoped>
.sort-trigger {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
}
.sort-trigger:hover:not(:disabled) {
  color: var(--color-accent);
  background: var(--color-accent-soft);
}
.sort-trigger:disabled { opacity: .5; cursor: not-allowed; }
.sort-menu { display: grid; gap: 2px; }
.sort-menu button {
  padding: 7px 10px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--color-text);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
}
.sort-menu button:hover {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
</style>
