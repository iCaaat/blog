<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { bodyImageViews, bodyRegions } from './healthRecords.js'
import bodyAtlas from './assets/body-atlas.png'

const props = defineProps({ records: { type: Array, required: true } })
const emit = defineEmits(['select'])
const view = ref('front')
const crop = computed(() => bodyImageViews[view.value])
const viewBox = computed(() => Object.values(crop.value).join(' '))
const stage = ref(null)
const figure = ref(null)
const callouts = new Map()
const lines = ref([])
let observer

function groupRegions(list) {
  const grouped = []
  for (const region of list) {
    const records = props.records.filter(record => record.region === region.id)
    for (const recovered of [false, true]) {
      const entries = records.filter(record => Boolean(record.resolvedAt) === recovered)
      if (entries.length) grouped.push({ ...region, recovered, entries, key: region.id + recovered })
    }
  }
  return grouped
}

const groups = computed(() =>
  groupRegions(bodyRegions.filter(item => item.view === view.value)).sort((a, b) => a.y - b.y),
)
const generalGroups = computed(() =>
  groupRegions(bodyRegions.filter(item => item.view === 'general')),
)
const left = computed(() => groups.value.filter(group => group.side === 'left'))
const right = computed(() => groups.value.filter(group => group.side === 'right'))
const viewCount = side => props.records.filter(row => row.region.startsWith(side.toUpperCase() + '_')).length
const entryTooltip = entry => entry.title
  + (entry.duration ? `（持续 ${entry.duration}）` : '')
  + (entry.description ? `：${entry.description}` : '')

function rememberCallout(key, element) {
  if (element) callouts.set(key, element)
  else callouts.delete(key)
}

function measure() {
  if (!stage.value || !figure.value) return
  const frame = stage.value.getBoundingClientRect()
  const body = figure.value.getBoundingClientRect()
  const { x: cropX, y: cropY, width, height } = crop.value
  lines.value = groups.value.flatMap(group => {
    const label = callouts.get(group.key)?.getBoundingClientRect()
    if (!label) return []
    const sharedPoint = groups.value.some(other => other.id === group.id && other.recovered !== group.recovered)
    const offset = sharedPoint ? (group.recovered ? 4.5 : -4.5) : 0
    const x = body.left - frame.left + (group.x - cropX) * body.width / width + offset
    const y = body.top - frame.top + (group.y - cropY) * body.height / height
    const endX = (group.side === 'left' ? label.right : label.left) - frame.left
    const endY = label.top + label.height / 2 - frame.top
    const mid = (x + endX) / 2
    return [{ key: group.key, recovered: group.recovered, x, y,
      path: `M ${x} ${y} C ${mid} ${y}, ${mid} ${endY}, ${endX} ${endY}` }]
  })
}

watch(groups, async () => {
  await nextTick()
  measure()
}, { flush: 'post' })
onMounted(() => {
  observer = new ResizeObserver(measure)
  observer.observe(stage.value)
  observer.observe(figure.value)
  measure()
})
onUnmounted(() => observer?.disconnect())
</script>

<template>
  <div class="body-map">
    <div class="map-toolbar">
      <div class="map-views" aria-label="人体视图">
        <button v-for="option in ['front', 'back']" :key="option" type="button"
          :aria-pressed="view === option" @click="view = option">
          {{ option === 'front' ? '正面' : '背面' }}<span v-if="viewCount(option)"> {{ viewCount(option) }}</span>
        </button>
      </div>
      <div class="legend"><span class="active-status">● 当前异常</span><span class="recovered-status">● 已恢复</span></div>
    </div>
    <div ref="stage" class="map-stage">
      <div v-for="(side, idx) in [left, right]" :key="idx" class="map-callouts" :class="idx ? 'right' : 'left'">
        <button v-for="group in side" :key="group.key" :ref="element => rememberCallout(group.key, element)"
          class="callout" :class="group.recovered ? 'recovered' : 'active'" type="button"
          :title="group.entries.map(entryTooltip).join('；')"
          @click="emit('select', group.entries[0].id)">
          <span class="callout-region">{{ group.label }} · {{ group.recovered ? '已恢复' : '异常' }}</span>
          <strong>{{ group.entries[0].title }}</strong>
          <span v-if="group.entries[0].duration" class="callout-meta">持续 {{ group.entries[0].duration }}</span>
          <span v-if="group.entries[0].description" class="callout-detail">{{ group.entries[0].description }}</span>
          <small v-if="group.entries.length > 1">另有 {{ group.entries.length - 1 }} 条</small>
        </button>
      </div>
      <svg ref="figure" class="body-figure" :viewBox="viewBox" role="img"
        :aria-label="view === 'front' ? '人体正面示意图' : '人体背面示意图'">
        <image :href="bodyAtlas" width="1254" height="1254" />
      </svg>
      <svg class="map-connectors" aria-hidden="true">
        <g v-for="line in lines" :key="line.key" :class="line.recovered ? 'recovered' : 'active'">
          <path :d="line.path" fill="none" stroke="currentColor" stroke-width="1.6" />
          <circle :cx="line.x" :cy="line.y" r="4" fill="currentColor" stroke="var(--color-surface)" stroke-width="1.5" />
        </g>
      </svg>
    </div>
    <div v-if="generalGroups.length" class="general-strip" aria-label="全身或其他部位异常">
      <button v-for="group in generalGroups" :key="group.key"
        class="callout" :class="group.recovered ? 'recovered' : 'active'" type="button"
        :title="group.entries.map(entryTooltip).join('；')"
        @click="emit('select', group.entries[0].id)">
        <span class="callout-region">{{ group.label }} · {{ group.recovered ? '已恢复' : '异常' }}</span>
        <strong>{{ group.entries[0].title }}</strong>
        <span v-if="group.entries[0].duration" class="callout-meta">持续 {{ group.entries[0].duration }}</span>
        <span v-if="group.entries[0].description" class="callout-detail">{{ group.entries[0].description }}</span>
        <small v-if="group.entries.length > 1">另有 {{ group.entries.length - 1 }} 条</small>
      </button>
    </div>
    <p v-if="!groups.length && !generalGroups.length" class="map-empty">{{ view === 'front' ? '正面' : '背面' }}暂无异常或恢复记录</p>
  </div>
</template>

<style scoped>
.body-map { --condition-active: #b35139; --condition-recovered: #287a63; border: 1px solid var(--color-border); border-radius: 12px; padding: 16px; }
html[data-color-mode='dark'] .body-map { --condition-active: #f1a18c; --condition-recovered: #87d8b4; }
.map-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.map-views { display: inline-flex; gap: 3px; background: var(--color-bg); border: 1px solid var(--color-border); border-radius: 7px; padding: 3px; }
.map-views button { border: 0; background: transparent; border-radius: 5px; padding: 5px 11px; cursor: pointer; color: var(--color-muted); font-size: 13px; }
.map-views button[aria-pressed='true'] { background: var(--color-accent-soft); color: var(--color-accent); font-weight: 700; }
.map-views button span { margin-left: 3px; }
.legend { display: flex; flex-wrap: wrap; gap: 8px 14px; font-size: 12px; }
.active-status, .map-connectors .active { color: var(--condition-active); }
.recovered-status, .map-connectors .recovered { color: var(--condition-recovered); }
.map-stage { display: grid; grid-template-columns: minmax(0, 1fr) minmax(104px, 212px) minmax(0, 1fr); align-items: center; gap: 24px; position: relative; padding: 12px 4px; min-height: 360px; }
.map-callouts { min-width: 0; display: grid; align-content: center; gap: 8px; z-index: 2; }
.map-callouts.left { grid-area: 1 / 1; }
.map-callouts.right { grid-area: 1 / 3; }
.callout { display: grid; gap: 2px; text-align: left; background: var(--color-surface); border: 1px solid color-mix(in srgb, currentColor 40%, var(--color-border)); color: var(--condition-active); border-radius: 8px; padding: 7px 9px; cursor: pointer; min-width: 0; overflow-wrap: anywhere; }
.callout.recovered { color: var(--condition-recovered); }
.callout-region { font-size: 11px; }
.callout strong { color: var(--color-text); font-size: 13px; line-height: 1.4; }
.callout-meta { font-size: 11px; color: var(--color-muted); }
.callout-detail { font-size: 12px; color: var(--color-muted); overflow: hidden; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.callout small { font-size: 11px; color: var(--color-muted); }
.general-strip { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 8px; margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--color-border); }
.body-figure { grid-area: 1 / 2; display: block; width: 100%; max-width: 212px; height: auto; aspect-ratio: 610 / 1225; justify-self: center; overflow: hidden; }
.body-figure image { opacity: .88; }
.map-connectors { position: absolute; inset: 0; width: 100%; height: 100%; overflow: visible; pointer-events: none; z-index: 1; }
.map-empty { text-align: center; color: var(--color-muted); font-size: 13px; }
@media (max-width: 620px) {
  .body-map { padding: 10px; }
  .map-stage { grid-template-columns: minmax(0, 1fr) 116px minmax(0, 1fr); gap: 8px; padding: 10px 0; min-height: 280px; }
  .callout { padding: 5px; }
  .callout strong { font-size: 12px; }
  .callout-detail, .callout-region, .callout-meta { font-size: 11px; }
  .general-strip { grid-template-columns: 1fr; }
}
@media (max-width: 360px) {
  .map-stage { grid-template-columns: minmax(0, 1fr) 96px minmax(0, 1fr); gap: 6px; }
}
</style>
