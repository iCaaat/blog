<script setup>
import { computed, ref, watch } from 'vue'
import { MoreHorizontal } from '@lucide/vue'
import { ElButton, ElPopover } from 'element-plus'
import { hasHolidayYear, isHolidayRepeat } from './holidays.js'
import { localReminder } from './recurrence.js'
import { LIST_STYLES } from './taskNumbering.js'

const props = defineProps({
  task: { type: Object, required: true },
  rootTask: Boolean,
  allowList: Boolean,
  groups: { type: Array, required: true },
  calendar: { type: Object, required: true },
  disabled: Boolean,
})
const emit = defineEmits(['group', 'list-style', 'reminder', 'repeat'])

const open = ref(false)
const timeValue = ref('')
const dirtyTime = ref(false)
const timeError = ref('')

const repeatValue = computed(() => props.task.repeatArchived ? '' : (props.task.repeat || ''))
const missingHoliday = computed(() =>
  isHolidayRepeat(props.task.repeat)
  && !props.task.repeatArchived
  && (props.task.repeatPending || (timeValue.value && !hasHolidayYear(props.calendar, new Date(timeValue.value).getFullYear()))),
)

watch(open, value => {
  if (!value) return
  timeValue.value = props.task.reminderAt ? localReminder(new Date(props.task.reminderAt)) : (props.task.reminder || '')
  dirtyTime.value = false
  timeError.value = ''
})

function commitTime() {
  if (!dirtyTime.value) return true
  if (timeValue.value && !Number.isFinite(new Date(timeValue.value).getTime())) {
    timeError.value = '请填写完整的日期和时间'
    return false
  }
  emit('reminder', timeValue.value)
  dirtyTime.value = false
  timeError.value = ''
  return true
}

function finish() {
  if (commitTime()) open.value = false
}

function clearReminder() {
  timeValue.value = ''
  dirtyTime.value = false
  timeError.value = ''
  emit('reminder', '')
  open.value = false
}

function onGroupChange(event) {
  if (commitTime()) {
    emit('group', event.target.value)
    open.value = false
  }
}

function onListStyleChange(event) {
  if (commitTime()) {
    emit('list-style', event.target.value)
    open.value = false
  }
}

function onRepeatChange(event) {
  if (commitTime()) {
    emit('repeat', event.target.value)
    open.value = false
  }
}
</script>

<template>
  <ElPopover v-model:visible="open" trigger="click" placement="bottom-end" :width="268" :disabled="disabled" @hide="commitTime">
    <template #reference>
      <button type="button" class="options-trigger" title="任务选项" aria-label="任务选项" :disabled="disabled" @click.stop>
        <MoreHorizontal :size="15" :stroke-width="1.8" aria-hidden="true" />
      </button>
    </template>
    <div class="options-panel" @keydown.esc="open = false">
      <label v-if="rootTask">
        <span>所属分组</span>
        <select :value="task.groupId || ''" @change="onGroupChange">
          <option value="">未分组</option>
          <option v-for="group in groups" :key="group.id" :value="group.id">{{ group.name }}</option>
        </select>
      </label>
      <label v-if="allowList">
        <span>子任务编号</span>
        <select :value="task.childListStyle || ''" @change="onListStyleChange">
          <option v-for="style in LIST_STYLES" :key="style.value" :value="style.value">{{ style.label }}</option>
        </select>
      </label>
      <label>
        <span>提醒时间</span>
        <input v-model="timeValue" type="datetime-local" @input="dirtyTime = true; timeError = ''" @keydown.enter.prevent="finish" />
      </label>
      <label>
        <span>重复</span>
        <select :value="repeatValue" @change="onRepeatChange">
          <option value="">不重复</option>
          <option value="daily">每天</option>
          <option value="weekly">每周</option>
          <option value="monthly">每月</option>
          <option value="yearly">每年</option>
          <option value="workday">法定工作日（含调休）</option>
          <option value="holiday">法定节假日</option>
        </select>
      </label>
      <small v-if="repeatValue">{{ timeValue ? '下一周期自动新增任务，保留本次记录。' : '请设置提醒日期和时间以启用重复。' }}</small>
      <small v-if="missingHoliday" class="options-error">所需年份节假日数据缺失，请在工作日历中手动更新。</small>
      <small v-if="timeError" class="options-error" role="alert">{{ timeError }}</small>
      <div class="options-actions">
        <ElButton v-if="timeValue || task.reminderAt" text size="small" @click="clearReminder">清除提醒</ElButton>
        <ElButton type="primary" size="small" @click="finish">完成</ElButton>
      </div>
    </div>
  </ElPopover>
</template>

<style scoped>
.options-trigger {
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
.options-trigger:hover:not(:disabled) {
  color: var(--color-accent);
  background: var(--color-accent-soft);
}
.options-trigger:disabled { opacity: .5; cursor: not-allowed; }
.options-panel { display: grid; gap: 10px; font-size: 13px; }
.options-panel label { display: grid; gap: 4px; color: var(--color-text); font-weight: 600; }
.options-panel select,
.options-panel input {
  width: 100%;
  min-width: 0;
  height: 34px;
  padding: 4px 8px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-surface);
  color: var(--color-text);
  font-weight: 400;
}
.options-panel small { color: var(--color-muted); font-size: 12px; line-height: 1.45; }
.options-error { color: var(--el-color-danger); }
.options-actions { display: flex; justify-content: flex-end; gap: 6px; margin-top: 2px; }
.options-actions :deep(.el-button) { margin: 0; }
</style>
