<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { Bell, ChevronRight, GripVertical, Plus, X } from '@lucide/vue'
import { formatListMarker } from './taskNumbering.js'
import { isTodayHeading } from './weeklyPlan.js'
import TodoSortMenu from './TodoSortMenu.vue'
import TodoTaskOptions from './TodoTaskOptions.vue'

defineOptions({ name: 'TodoTaskRow' })

const props = defineProps({
  task: { type: Object, required: true },
  depth: { type: Number, required: true },
  marker: { type: String, default: '' },
  groups: { type: Array, required: true },
  calendar: { type: Object, required: true },
  clock: { type: Number, required: true },
  focusId: { type: String, default: '' },
  dragId: { type: String, default: '' },
  disabled: Boolean,
})

const emit = defineEmits([
  'toggle-fold',
  'toggle-done',
  'update-text',
  'add-sibling',
  'add-child',
  'remove',
  'sort-children',
  'set-group',
  'set-list-style',
  'set-reminder',
  'set-repeat',
  'drag-start',
  'drag-end',
  'drop-on',
  'focused',
])

const textInput = ref(null)
const dragOver = ref(false)
const isToday = computed(() => props.depth === 1 && !props.task.done && isTodayHeading(props.task.text, props.clock))
const overdue = computed(() => !props.task.done && Boolean(props.task.reminderAt) && Date.parse(props.task.reminderAt) < props.clock)
const reminderLabel = computed(() => {
  if (!props.task.reminderAt) return ''
  const d = new Date(props.task.reminderAt)
  if (Number.isNaN(d.getTime())) return ''
  return d.toLocaleString('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' })
})

watch(() => props.focusId, async id => {
  if (id === props.task.id) {
    await nextTick()
    textInput.value?.focus()
    emit('focused')
  }
}, { immediate: true })

function onKeydown(event) {
  if (event.key !== 'Tab' || event.shiftKey || event.ctrlKey || event.altKey || event.metaKey || event.isComposing) return
  event.preventDefault()
  if (props.task.text.trim()) emit('add-sibling', props.task)
}

function onDrop(event) {
  event.preventDefault()
  event.stopPropagation()
  dragOver.value = false
  if (props.dragId && props.dragId !== props.task.id) emit('drop-on', props.task.id)
}
</script>

<template>
  <li class="task-item">
    <div class="task-row" :class="{ 'drag-over': dragOver, done: task.done, 'is-today': isToday }"
      @dragover.prevent.stop="dragOver = Boolean(dragId && dragId !== task.id)"
      @dragleave="dragOver = false"
      @drop="onDrop">
      <button type="button" class="drag-handle" draggable="true" aria-label="拖动排序" :disabled="disabled"
        @dragstart.stop="e => { e.dataTransfer.setData('text/plain', task.id); e.dataTransfer.effectAllowed = 'move'; emit('drag-start', task.id) }"
        @dragend="dragOver = false; emit('drag-end')">
        <GripVertical :size="14" :stroke-width="1.8" aria-hidden="true" />
      </button>
      <button type="button" class="fold-btn" :class="{ expanded: task.children.length && !task.collapsed }"
        :disabled="!task.children.length" :aria-label="task.collapsed ? '展开子任务' : '折叠子任务'"
        @click="emit('toggle-fold', task.id)">
        <ChevronRight v-if="task.children.length" :size="14" :stroke-width="2" aria-hidden="true" />
      </button>
      <input type="checkbox" class="task-check" :checked="task.done" :disabled="disabled"
        :aria-label="`完成 ${task.text || '任务'}`"
        @change="emit('toggle-done', { id: task.id, done: $event.target.checked })" />
      <span v-if="marker" class="task-marker">{{ marker }}</span>
      <input ref="textInput" class="task-text" :value="task.text" :title="task.text"
        :disabled="disabled" placeholder="输入任务内容…"
        @input="emit('update-text', { id: task.id, text: $event.target.value })"
        @keydown="onKeydown" />
      <span v-if="isToday" class="today-badge">今天</span>
      <span v-if="reminderLabel" class="reminder-badge" :class="{ overdue }" :title="overdue ? '已过期，尚未完成' : '提醒时间'">
        <Bell :size="11" :stroke-width="2" aria-hidden="true" />{{ reminderLabel }}
      </span>
      <div class="row-actions">
        <TodoSortMenu v-if="task.children.length >= 2" label="排序子任务" :disabled="disabled"
          @sort="mode => emit('sort-children', { id: task.id, mode })" />
        <button v-if="depth < 3" type="button" class="icon-btn" title="添加子任务" aria-label="添加子任务" :disabled="disabled"
          @click="emit('add-child', { id: task.id, depth })">
          <Plus :size="15" :stroke-width="1.8" aria-hidden="true" />
        </button>
        <button type="button" class="icon-btn danger" title="删除任务" aria-label="删除任务" :disabled="disabled"
          @click="emit('remove', task)">
          <X :size="15" :stroke-width="1.8" aria-hidden="true" />
        </button>
        <TodoTaskOptions :task="task" :root-task="depth === 1" :allow-list="depth < 3"
          :groups="groups" :calendar="calendar" :disabled="disabled"
          @group="groupId => emit('set-group', { id: task.id, groupId })"
          @list-style="style => emit('set-list-style', { id: task.id, style })"
          @reminder="value => emit('set-reminder', { task, value })"
          @repeat="repeat => emit('set-repeat', { id: task.id, repeat })" />
      </div>
    </div>
    <ul v-if="!task.collapsed && task.children.length" class="child-list">
      <TodoTaskRow v-for="(child, index) in task.children" :key="child.id"
        :task="child" :depth="depth + 1" :marker="formatListMarker(task.childListStyle, index)"
        :groups="groups" :calendar="calendar" :clock="clock" :focus-id="focusId" :drag-id="dragId" :disabled="disabled"
        @toggle-fold="emit('toggle-fold', $event)"
        @toggle-done="emit('toggle-done', $event)"
        @update-text="emit('update-text', $event)"
        @add-sibling="emit('add-sibling', $event)"
        @add-child="emit('add-child', $event)"
        @remove="emit('remove', $event)"
        @sort-children="emit('sort-children', $event)"
        @set-group="emit('set-group', $event)"
        @set-list-style="emit('set-list-style', $event)"
        @set-reminder="emit('set-reminder', $event)"
        @set-repeat="emit('set-repeat', $event)"
        @drag-start="emit('drag-start', $event)"
        @drag-end="emit('drag-end')"
        @drop-on="emit('drop-on', $event)"
        @focused="emit('focused')" />
    </ul>
  </li>
</template>

<style scoped>
.task-item { list-style: none; }
.task-row {
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 40px;
  padding: 4px 6px;
  border-radius: 8px;
  border: 1px solid transparent;
}
.task-row:hover { background: color-mix(in srgb, var(--color-accent-soft) 55%, transparent); }
.task-row.is-today {
  background: color-mix(in srgb, var(--color-accent-soft) 52%, transparent);
  border-left: 2px solid var(--color-accent);
}
.task-row.drag-over { border-color: var(--color-accent); background: var(--color-accent-soft); }
.drag-handle,
.fold-btn,
.icon-btn {
  display: inline-grid;
  place-items: center;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  flex-shrink: 0;
}
.drag-handle { width: 20px; height: 28px; cursor: grab; opacity: .55; }
.drag-handle:hover { opacity: 1; color: var(--color-text); }
.fold-btn { width: 20px; height: 24px; }
.fold-btn:disabled { cursor: default; }
.fold-btn.expanded svg { transform: rotate(90deg); }
.fold-btn svg { transition: transform .15s ease; }
.task-check { width: 16px; height: 16px; accent-color: var(--color-accent); cursor: pointer; flex-shrink: 0; }
.task-marker { font-size: 13px; color: var(--color-accent); font-variant-numeric: tabular-nums; flex-shrink: 0; }
.task-text {
  flex: 1;
  min-width: 80px;
  padding: 4px 2px;
  border: 0;
  background: transparent;
  color: var(--color-text);
  font-size: 14px;
}
.task-row.done .task-text { color: var(--color-muted); text-decoration: line-through; }
.task-text:focus { outline: none; background: color-mix(in srgb, var(--color-accent-soft) 45%, transparent); border-radius: 4px; }
.today-badge {
  display: inline-flex;
  align-items: center;
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  color: var(--color-accent);
  background: var(--color-accent-soft);
  white-space: nowrap;
  flex-shrink: 0;
}
.reminder-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 11px;
  color: var(--color-muted);
  background: color-mix(in srgb, var(--color-border) 45%, transparent);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
.reminder-badge.overdue {
  color: var(--el-color-danger);
  background: color-mix(in srgb, var(--el-color-danger) 14%, transparent);
  font-weight: 600;
}
.row-actions { display: inline-flex; align-items: center; gap: 2px; flex-shrink: 0; }
.icon-btn { width: 28px; height: 28px; }
.icon-btn:hover:not(:disabled) { color: var(--color-accent); background: var(--color-accent-soft); }
.icon-btn.danger:hover:not(:disabled) { color: var(--el-color-danger); background: color-mix(in srgb, var(--el-color-danger) 12%, transparent); }
.icon-btn:disabled { opacity: .5; cursor: not-allowed; }
.child-list { margin: 2px 0 4px 26px; padding: 0 0 0 10px; border-left: 1px solid var(--color-border); }
@media (max-width: 640px) {
  .task-row { flex-wrap: wrap; gap: 4px; padding: 6px 4px; }
  .task-text { min-width: calc(100% - 96px); }
  .reminder-badge { margin-left: 48px; }
  .row-actions { margin-left: auto; }
  .child-list { margin-left: 14px; padding-left: 8px; }
}
</style>
