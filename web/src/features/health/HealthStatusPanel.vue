<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { Activity, CheckCircle2, Clock, Pencil, Plus, RefreshCw, Ruler, Scale, Trash2 } from '@lucide/vue'
import { ElButton, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import BodyStatusMap from './BodyStatusMap.vue'
import { bodyRegions, dateTimeText, localDateTime, recordId, regionDisplayText } from './healthRecords.js'
import { deleteAbnormality, deleteMeasurement, readHealthStatus, saveAbnormality, saveMeasurement } from './healthApi.js'

const emit = defineEmits(['unauthorized'])
const snapshot = ref(null)
const loading = ref(false)
const pending = ref(false)
const loadError = ref('')
const formError = ref('')
const abnormalityDraft = ref(null)
const measurementDraft = ref(null)
const abnormalityEditor = ref(null)
const measurementEditor = ref(null)
const abnormalityHistory = ref(null)
let loadAbort

const abnormalities = computed(() => snapshot.value?.abnormalities || [])
const measurements = computed(() => snapshot.value?.measurements || [])
const unresolvedCount = computed(() => abnormalities.value.filter(record => !record.resolvedAt).length)
const editing = computed(() => Boolean(abnormalityDraft.value || measurementDraft.value))
const disabled = computed(() => pending.value || editing.value)
const frontRegions = bodyRegions.filter(region => region.view === 'front')
const backRegions = bodyRegions.filter(region => region.view === 'back')
const generalRegions = bodyRegions.filter(region => region.view === 'general')

const numberText = value => value == null ? '—' : String(Number(value))
const latestHeight = computed(() => measurements.value.find(record => record.heightCm != null))
const latestWeight = computed(() => measurements.value.find(record => record.weightKg != null))
const latestPressure = computed(() => measurements.value.find(record => record.systolic != null))
const pressureText = row => row?.systolic == null ? '—' : `${row.systolic}/${row.diastolic}`
const metricCards = computed(() => [
  { label: '身高', icon: Ruler, value: numberText(latestHeight.value?.heightCm), unit: 'cm', row: latestHeight.value },
  { label: '体重', icon: Scale, value: numberText(latestWeight.value?.weightKg), unit: 'kg', row: latestWeight.value },
  { label: '血压', icon: Activity, value: pressureText(latestPressure.value), unit: 'mmHg', row: latestPressure.value },
])

async function refresh() {
  if (loading.value) return
  const controller = new AbortController()
  loadAbort = controller
  loading.value = true
  loadError.value = ''
  try {
    const result = await readHealthStatus(controller.signal)
    if (!controller.signal.aborted) snapshot.value = result
  } catch (error) {
    if (controller.signal.aborted) return
    snapshot.value = null
    if (error.status === 401) emit('unauthorized')
    else loadError.value = error.message || '健康情况加载失败'
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

function onVisible() {
  if (document.visibilityState === 'visible' && !disabled.value) refresh()
}
onMounted(() => {
  refresh()
  document.addEventListener('visibilitychange', onVisible)
})
onUnmounted(() => {
  loadAbort?.abort()
  document.removeEventListener('visibilitychange', onVisible)
})

async function openAbnormality(record = null) {
  if (disabled.value) return
  formError.value = ''
  abnormalityDraft.value = {
    id: record?.id || recordId(), revision: record?.revision || 0,
    region: record?.region || '', title: record?.title || '', description: record?.description || '',
    duration: record?.duration || '',
    observedAt: record ? record.observedAt.slice(0, 16) : localDateTime(),
    state: record?.resolvedAt ? 'recovered' : 'active',
    resolvedAt: record?.resolvedAt?.slice(0, 16) || '',
  }
  await nextTick()
  abnormalityEditor.value?.scrollIntoView({ block: 'nearest' })
}

function changeState() {
  if (abnormalityDraft.value.state === 'recovered' && !abnormalityDraft.value.resolvedAt) {
    abnormalityDraft.value.resolvedAt = localDateTime()
  }
}

async function openMeasurement(record = null) {
  if (disabled.value) return
  formError.value = ''
  measurementDraft.value = {
    id: record?.id || recordId(), revision: record?.revision || 0,
    measuredAt: record ? record.measuredAt.slice(0, 16) : localDateTime(),
    heightCm: record?.heightCm ?? '', weightKg: record?.weightKg ?? '',
    systolic: record?.systolic ?? '', diastolic: record?.diastolic ?? '',
  }
  await nextTick()
  measurementEditor.value?.scrollIntoView({ block: 'nearest' })
}

function closeForm() {
  abnormalityDraft.value = null
  measurementDraft.value = null
  formError.value = ''
}

function handleError(error) {
  if (error.status === 401) {
    emit('unauthorized')
    return
  }
  const message = error.status === 409 || error.status === 404
    ? '记录已更新或不存在，请重新打开后操作。' : error.message || '操作失败，请重试。'
  if (editing.value) formError.value = message
  else ElMessage.error(message)
  if (error.status === 409 || error.status === 404) refresh()
}

async function mutate(action, message) {
  if (pending.value) return
  pending.value = true
  formError.value = ''
  try {
    await action()
    closeForm()
    ElMessage.success(message)
    await refresh()
  } catch (error) {
    handleError(error)
  } finally {
    pending.value = false
  }
}

function submitAbnormality() {
  const { id, state, ...data } = abnormalityDraft.value
  if (!data.region || !data.title.trim() || !data.observedAt) return
  const resolvedAt = state === 'recovered' ? data.resolvedAt : null
  if (state === 'recovered' && (!resolvedAt || resolvedAt < data.observedAt)) {
    formError.value = '请选择不早于发现时间的恢复时间。'
    return
  }
  mutate(() => saveAbnormality(id, {
    ...data,
    duration: data.duration?.trim() || null,
    resolvedAt,
  }), '身体情况已保存')
}

const nullableNumber = value => value === '' || value == null ? null : Number(value)
function submitMeasurement() {
  const { id, measuredAt, revision, ...fields } = measurementDraft.value
  const data = Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, nullableNumber(value)]))
  if (!measuredAt || Object.values(data).every(value => value == null)) {
    formError.value = '请选择测量时间，并填写至少一项。'
    return
  }
  if ((data.systolic == null) !== (data.diastolic == null)) {
    formError.value = '血压需要同时填写收缩压和舒张压。'
    return
  }
  mutate(() => saveMeasurement(id, { measuredAt, revision, ...data }), '测量记录已保存')
}

function recover(record) {
  const { id, ...data } = record
  mutate(() => saveAbnormality(id, { ...data, resolvedAt: localDateTime() }), '已标记恢复')
}

async function remove(kind, record) {
  if (disabled.value) return
  try {
    await ElMessageBox.confirm(kind === 'abnormality' ? `确定删除「${record.title}」的身体情况记录？`
      : `确定删除 ${dateTimeText(record.measuredAt)} 的测量记录？`, '删除记录',
    { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  const action = kind === 'abnormality' ? deleteAbnormality : deleteMeasurement
  mutate(() => action(record.id, record.revision), '记录已删除')
}

async function showRecord(id) {
  abnormalityHistory.value.open = true
  await nextTick()
  document.getElementById('abnormality-' + id)?.scrollIntoView({ block: 'nearest' })
}
</script>

<template>
  <section class="status-panel" aria-labelledby="health-status-heading">
    <header class="status-header">
      <div class="status-heading">
        <span class="status-icon"><Activity :size="23" :stroke-width="1.7" /></span>
        <div><h2 id="health-status-heading">健康情况</h2><p>身体异常与健康指标</p></div>
      </div>
      <ElButton text :disabled="loading || disabled" aria-label="刷新健康情况" @click="refresh"><RefreshCw :size="16" />刷新</ElButton>
    </header>

    <p v-if="loading && !snapshot" class="status-message" role="status">正在加载健康情况…</p>
    <p v-else-if="loadError" class="status-message" role="alert">{{ loadError }} <ElButton text @click="refresh">重新加载</ElButton></p>
    <div v-else-if="snapshot" class="status-content">
      <section aria-labelledby="body-status-heading">
        <header class="block-heading">
          <div><h3 id="body-status-heading">身体异常</h3><p>当前异常 {{ unresolvedCount }} 条 · 已恢复 {{ abnormalities.length - unresolvedCount }} 条</p></div>
          <ElButton type="primary" :disabled="disabled" @click="openAbnormality()"><Plus :size="17" /> 记录异常</ElButton>
        </header>

        <form v-if="abnormalityDraft" ref="abnormalityEditor" class="status-form" @submit.prevent="submitAbnormality">
          <h4>{{ abnormalityDraft.revision ? '编辑身体情况' : '记录身体异常' }}</h4>
          <div class="fields">
            <label>部位
              <select v-model="abnormalityDraft.region" required :disabled="pending">
                <option value="" disabled>请选择部位</option>
                <optgroup label="正面"><option v-for="region in frontRegions" :key="region.id" :value="region.id">{{ region.label }}</option></optgroup>
                <optgroup label="背面"><option v-for="region in backRegions" :key="region.id" :value="region.id">{{ region.label }}</option></optgroup>
                <optgroup label="全身 / 其他"><option v-for="region in generalRegions" :key="region.id" :value="region.id">{{ region.label }}</option></optgroup>
              </select>
            </label>
            <label>发现时间 <input v-model="abnormalityDraft.observedAt" type="datetime-local" required :disabled="pending" /></label>
            <label class="wide">异常名称 <ElInput v-model="abnormalityDraft.title" maxlength="100" placeholder="简要记录异常情况" :disabled="pending" /></label>
            <label class="wide">说明（选填） <ElInput v-model="abnormalityDraft.description" type="textarea" :rows="3" maxlength="2000" :disabled="pending" /></label>
            <label>持续时间（选填） <ElInput v-model="abnormalityDraft.duration" maxlength="60" placeholder="如：30 分钟、2 小时、3 天" :disabled="pending" /></label>
            <label>状态
              <select v-model="abnormalityDraft.state" :disabled="pending" @change="changeState">
                <option value="active">当前异常</option><option value="recovered">已恢复</option>
              </select>
            </label>
            <label v-if="abnormalityDraft.state === 'recovered'" class="wide">恢复时间
              <input v-model="abnormalityDraft.resolvedAt" type="datetime-local" required :disabled="pending" />
            </label>
          </div>
          <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
          <div class="actions">
            <ElButton :disabled="pending" @click="closeForm">取消</ElButton>
            <ElButton native-type="submit" type="primary" :loading="pending"
              :disabled="!abnormalityDraft.region || !abnormalityDraft.title.trim()">保存异常记录</ElButton>
          </div>
        </form>

        <BodyStatusMap :records="abnormalities" @select="showRecord" />
        <details ref="abnormalityHistory" class="history">
          <summary>全部异常记录 <span>{{ abnormalities.length }} 条</span></summary>
          <p v-if="!abnormalities.length" class="history-empty">暂无异常记录</p>
          <article v-for="record in abnormalities" :id="'abnormality-' + record.id" :key="record.id" class="history-card">
            <header><strong>{{ record.title }}</strong><span class="condition-badge" :class="record.resolvedAt ? 'recovered' : 'active'">{{ record.resolvedAt ? '已恢复' : '当前异常' }}</span></header>
            <p class="record-meta">{{ regionDisplayText(record.region) }}
              · 发现 <time :datetime="record.observedAt">{{ dateTimeText(record.observedAt) }}</time><template v-if="record.duration"> · 持续 {{ record.duration }}</template></p>
            <p v-if="record.resolvedAt" class="record-meta">恢复 <time :datetime="record.resolvedAt">{{ dateTimeText(record.resolvedAt) }}</time></p>
            <p v-if="record.description" class="description">{{ record.description }}</p>
            <div class="record-actions">
              <ElButton v-if="!record.resolvedAt" text :disabled="disabled" :aria-label="`标记恢复 ${record.title}`" @click="recover(record)"><CheckCircle2 :size="16" />标记恢复</ElButton>
              <ElButton text :disabled="disabled" :aria-label="`编辑异常 ${record.title}`" @click="openAbnormality(record)"><Pencil :size="15" />编辑</ElButton>
              <ElButton text type="danger" :disabled="disabled" :aria-label="`删除异常 ${record.title}`" @click="remove('abnormality', record)"><Trash2 :size="15" />删除</ElButton>
            </div>
          </article>
        </details>
      </section>

      <section class="metrics-section" aria-labelledby="metrics-heading">
        <header class="block-heading">
          <div><h3 id="metrics-heading">健康指标</h3><p>各项最近一次实测记录</p></div>
          <ElButton type="primary" :disabled="disabled" @click="openMeasurement()"><Plus :size="17" />记录测量</ElButton>
        </header>
        <div class="metric-grid">
          <article v-for="metric in metricCards" :key="metric.label" class="metric-card">
            <span class="metric-label"><component :is="metric.icon" :size="18" />{{ metric.label }}</span>
            <div class="metric-value"><strong>{{ metric.value }}</strong><small>{{ metric.unit }}</small></div>
            <time v-if="metric.row" :datetime="metric.row.measuredAt"><Clock :size="13" />{{ dateTimeText(metric.row.measuredAt) }}</time>
            <span v-else class="metric-time">暂无记录</span>
          </article>
        </div>
        <form v-if="measurementDraft" ref="measurementEditor" class="status-form" @submit.prevent="submitMeasurement">
          <h4>{{ measurementDraft.revision ? '编辑测量记录' : '记录测量' }}</h4>
          <div class="fields">
            <label class="wide">测量时间 <input v-model="measurementDraft.measuredAt" type="datetime-local" required :disabled="pending" /></label>
            <label>身高（cm）<input v-model="measurementDraft.heightCm" type="number" min="0.01" max="999.99" step="0.01" placeholder="选填" :disabled="pending" /></label>
            <label>体重（kg）<input v-model="measurementDraft.weightKg" type="number" min="0.01" max="999.99" step="0.01" placeholder="选填" :disabled="pending" /></label>
            <label>收缩压（mmHg）<input v-model="measurementDraft.systolic" type="number" min="1" max="999" step="1" placeholder="选填" :disabled="pending" /></label>
            <label>舒张压（mmHg）<input v-model="measurementDraft.diastolic" type="number" min="1" max="999" step="1" placeholder="选填" :disabled="pending" /></label>
          </div>
          <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
          <div class="actions">
            <ElButton :disabled="pending" @click="closeForm">取消</ElButton>
            <ElButton native-type="submit" type="primary" :loading="pending">保存测量记录</ElButton>
          </div>
        </form>
        <details class="history">
          <summary>测量历史 <span>{{ measurements.length }} 条</span></summary>
          <p v-if="!measurements.length" class="history-empty">暂无测量记录</p>
          <article v-for="record in measurements" :key="record.id" class="history-card measurement-row">
            <time class="record-meta" :datetime="record.measuredAt">{{ dateTimeText(record.measuredAt) }}</time>
            <div class="measurement-values">
              <span v-if="record.heightCm != null">身高 <strong>{{ numberText(record.heightCm) }}</strong> cm</span>
              <span v-if="record.weightKg != null">体重 <strong>{{ numberText(record.weightKg) }}</strong> kg</span>
              <span v-if="record.systolic != null">血压 <strong>{{ pressureText(record) }}</strong> mmHg</span>
            </div>
            <div class="record-actions">
              <ElButton text :disabled="disabled" :aria-label="`编辑测量 ${dateTimeText(record.measuredAt)}`" @click="openMeasurement(record)"><Pencil :size="15" />编辑</ElButton>
              <ElButton text type="danger" :disabled="disabled" :aria-label="`删除测量 ${dateTimeText(record.measuredAt)}`" @click="remove('measurement', record)"><Trash2 :size="15" />删除</ElButton>
            </div>
          </article>
        </details>
      </section>
    </div>
  </section>
</template>

<style scoped>
.status-panel { background: var(--color-surface); border: 1px solid var(--color-border); border-radius: var(--radius-card); margin-bottom: 22px; --condition-active: #b35139; --condition-recovered: #287a63; }
html[data-color-mode='dark'] .status-panel { --condition-active: #f1a18c; --condition-recovered: #87d8b4; }
.status-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 22px 26px; border-bottom: 1px solid var(--color-border); }
.status-heading { display: flex; align-items: center; gap: 14px; min-width: 0; }
.status-icon { width: 43px; height: 43px; border-radius: 11px; display: grid; place-items: center; flex-shrink: 0; background: var(--color-accent-soft); color: var(--color-accent); }
.status-heading h2 { font-size: 23px; }
.status-heading p, .block-heading p { margin-top: 4px; color: var(--color-muted); font-size: 13px; }
.status-content { padding: 22px 26px 26px; }
.status-message { padding: 25px; text-align: center; color: var(--color-muted); }
.block-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 14px; }
.block-heading h3 { font-size: 18px; }
.block-heading .el-button { min-height: 40px; }
.metrics-section { margin-top: 25px; padding-top: 24px; border-top: 1px solid var(--color-border); }
.metric-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
.metric-card { min-width: 0; padding: 17px 16px; border: 1px solid var(--color-border); border-radius: 10px; background: color-mix(in srgb, var(--color-accent-soft) 35%, var(--color-surface)); }
.metric-label { display: flex; align-items: center; gap: 7px; color: var(--color-muted); font-size: 13px; }
.metric-value { display: flex; align-items: baseline; gap: 5px; flex-wrap: wrap; margin: 10px 0 6px; color: var(--color-accent); }
.metric-value strong { font-size: clamp(24px, 3.6vw, 34px); font-variant-numeric: tabular-nums; line-height: 1.14; overflow-wrap: anywhere; }
.metric-value small { font-size: 12px; color: var(--color-muted); }
.metric-card time, .metric-time { display: flex; align-items: center; gap: 5px; color: var(--color-muted); font-size: 12px; overflow-wrap: anywhere; }
.status-form { display: grid; gap: 14px; padding: 16px; border-radius: 10px; border: 1px solid var(--color-border); margin: 12px 0; background: var(--color-bg); }
.status-form h4 { margin: 0; font-size: 16px; }
.fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.fields label { display: grid; gap: 6px; min-width: 0; font-size: 13px; font-weight: 650; }
.fields input, .fields select { width: 100%; min-width: 0; height: 39px; padding: 6px 8px; border: 1px solid var(--color-border); border-radius: 5px; background: var(--color-surface); color: var(--color-text); }
.fields :deep(.el-input__wrapper) { min-height: 39px; }
.wide { grid-column: 1 / -1; }
.form-error { font-size: 13px; color: var(--el-color-danger); }
.actions { display: flex; gap: 8px; justify-content: flex-end; }
.actions .el-button { margin: 0; min-height: 40px; }
.history { margin-top: 12px; border: 1px solid var(--color-border); border-radius: 9px; }
.history summary { padding: 12px; cursor: pointer; font-size: 14px; font-weight: 700; }
.history summary span { margin-left: 7px; font-weight: 400; color: var(--color-muted); font-size: 12px; }
.history-empty { padding: 0 15px 14px; color: var(--color-muted); font-size: 13px; }
.history-card { margin: 0 12px; padding: 12px 4px; border-top: 1px solid var(--color-border); overflow-wrap: anywhere; }
.history-card header { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.condition-badge { border-radius: 5px; padding: 3px 7px; font-size: 12px; white-space: nowrap; color: var(--condition-active); background: color-mix(in srgb, var(--condition-active) 12%, transparent); }
.condition-badge.recovered { color: var(--condition-recovered); background: color-mix(in srgb, var(--condition-recovered) 12%, transparent); }
.record-meta { color: var(--color-muted); font-size: 12px; margin-top: 4px; }
.description { white-space: pre-wrap; font-size: 14px; margin-top: 5px; }
.record-actions { display: flex; gap: 4px; justify-content: flex-end; flex-wrap: wrap; margin-top: 4px; }
.record-actions .el-button { margin: 0; }
.measurement-values { display: flex; flex-wrap: wrap; gap: 8px 16px; margin-top: 4px; font-size: 13px; color: var(--color-muted); }
.measurement-values strong { font-size: 15px; color: var(--color-text); }
@media (max-width: 620px) {
  .status-header, .status-content { padding: 17px 14px; }
  .block-heading h3 { font-size: 17px; }
  .metric-grid { grid-template-columns: 1fr; gap: 8px; }
  .metric-card { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 4px 8px; padding: 12px; }
  .metric-value { margin: 0; }
  .metric-card time, .metric-time { grid-column: 1 / -1; }
  .fields { grid-template-columns: 1fr 1fr; gap: 9px; }
  .status-form { padding: 12px; }
  .record-actions { justify-content: flex-start; }
  .record-actions .el-button { min-height: 40px; padding-inline: 7px; }
}
@media (max-width: 360px) {
  .fields { grid-template-columns: minmax(0, 1fr); }
}
</style>
