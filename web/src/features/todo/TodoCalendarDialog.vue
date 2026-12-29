<script setup>
import { computed, ref } from 'vue'
import { ChevronLeft, ChevronRight, RefreshCw } from '@lucide/vue'
import { ElButton, ElDialog } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import { dateKey, dayInfo, hasHolidayYear } from './holidays.js'

const props = defineProps({
  cache: { type: Object, required: true },
  busy: Boolean,
  message: { type: String, default: '' },
})
const visible = defineModel('visible', { type: Boolean, default: false })
const emit = defineEmits(['update'])

const cursor = ref(new Date())
const year = computed(() => cursor.value.getFullYear())
const month = computed(() => cursor.value.getMonth())
const known = computed(() => hasHolidayYear(props.cache, year.value))
const todayKey = computed(() => dateKey(new Date()))
const firstWeekday = computed(() => new Date(year.value, month.value, 1).getDay())
const daysInMonth = computed(() => new Date(year.value, month.value + 1, 0).getDate())

const cells = computed(() => {
  const list = []
  for (let i = 0; i < daysInMonth.value; i++) {
    const d = new Date(year.value, month.value, i + 1)
    const info = dayInfo(d, props.cache)
    const key = dateKey(d)
    const label = info.known ? (info.holiday ? info.name : info.makeup ? '调休补班' : info.work ? '工作日' : '周末') : '待更新'
    const kind = info.known ? (info.holiday ? 'holiday' : info.makeup ? 'makeup' : info.work ? 'work' : 'rest') : 'unknown'
    list.push({ day: i + 1, key, label, kind, info, isToday: key === todayKey.value })
  }
  return list
})

function shiftMonth(delta) {
  cursor.value = new Date(year.value, month.value + delta, 1)
}
</script>

<template>
  <ElDialog v-model="visible" title="工作日历" width="min(620px, calc(100vw - 24px))" append-to-body>
    <div class="cal-head">
      <div class="cal-nav">
        <ElButton text circle aria-label="上个月" @click="shiftMonth(-1)"><ChevronLeft :size="16" /></ElButton>
        <strong>{{ year }} 年 {{ month + 1 }} 月</strong>
        <ElButton text circle aria-label="下个月" @click="shiftMonth(1)"><ChevronRight :size="16" /></ElButton>
        <ElButton size="small" @click="cursor = new Date()">今天</ElButton>
      </div>
      <ElButton size="small" :loading="busy" @click="emit('update', year)">
        <RefreshCw :size="14" />更新节假日
      </ElButton>
    </div>
    <p v-if="!known" class="cal-notice">
      {{ year }} 年节假日数据缺失或尚未公布；仅显示普通周末参考，点击「更新节假日」可联网获取。
    </p>
    <div class="cal-grid">
      <small v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w" class="cal-weekday">{{ w }}</small>
      <span v-for="n in firstWeekday" :key="'e' + n" />
      <div v-for="cell in cells" :key="cell.key" class="cal-day" :class="[cell.kind, { today: cell.isToday }]"
        :title="`${cell.key} ${cell.label}`">
        <div class="cal-day-top">
          <b>{{ cell.day }}</b>
          <small v-if="cell.info.known && (cell.info.holiday || cell.info.makeup)">{{ cell.info.holiday ? '休' : '班' }}</small>
        </div>
        <em>{{ cell.label }}</em>
      </div>
    </div>
    <p class="cal-status" role="status">
      {{ message || (cache[year]?.updatedAt ? `缓存更新于 ${new Date(cache[year].updatedAt).toLocaleString('zh-CN')}` : known ? `使用内置 ${year} 年节假日数据，可离线使用。` : '可点击「更新节假日」获取已公布的年度安排。') }}
    </p>
    <p class="cal-source">数据来源：<a href="https://github.com/NateScarlet/holiday-cn" target="_blank" rel="noreferrer">holiday-cn</a> · 国务院放假安排 · MIT</p>
  </ElDialog>
</template>

<style scoped>
.cal-head, .cal-nav { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.cal-head { justify-content: space-between; margin-bottom: 12px; }
.cal-head :deep(svg) { margin-right: 4px; }
.cal-nav strong { min-width: 96px; text-align: center; }
.cal-notice { margin-bottom: 10px; padding: 8px 10px; border-radius: 6px; font-size: 12px; color: var(--el-color-warning); background: color-mix(in srgb, var(--el-color-warning) 12%, transparent); }
.cal-grid { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 6px; }
.cal-weekday { text-align: center; font-size: 12px; color: var(--color-muted); padding-bottom: 4px; }
.cal-day {
  min-height: 54px;
  padding: 5px 6px;
  border: 1px solid var(--color-border);
  border-radius: 7px;
  display: grid;
  align-content: space-between;
  font-size: 12px;
}
.cal-day-top { display: flex; justify-content: space-between; align-items: center; gap: 2px; }
.cal-day em { font-style: normal; font-size: 11px; color: var(--color-muted); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cal-day.holiday { background: color-mix(in srgb, #2e9a6d 12%, var(--color-surface)); }
.cal-day.holiday small { color: #2e9a6d; font-weight: 700; }
.cal-day.makeup { background: color-mix(in srgb, #c97a32 14%, var(--color-surface)); }
.cal-day.makeup small { color: #c97a32; font-weight: 700; }
.cal-day.rest { opacity: .82; }
.cal-day.today { border-color: var(--color-accent); box-shadow: inset 0 0 0 1px var(--color-accent); }
.cal-status, .cal-source { margin-top: 10px; font-size: 12px; color: var(--color-muted); }
.cal-source a { text-decoration: underline; }
@media (max-width: 520px) {
  .cal-grid { gap: 4px; }
  .cal-day { min-height: 46px; padding: 4px; }
  .cal-day em { font-size: 10px; }
}
</style>
