<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { ArrowLeft, CalendarDays, Clock, HeartPulse, LockKeyhole, Pencil, Pill, Plus, RefreshCw, RotateCcw, Trash2 } from '@lucide/vue'
import { ElButton, ElInput, ElMessage, ElMessageBox, ElOption, ElSelect } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import { RouterLink } from 'vue-router'
import { deleteMedication, listMedications, listMedicineChoices, medicineAttachmentUrl, saveMedication, unlockHealth } from './healthApi.js'
import HealthStatusPanel from './HealthStatusPanel.vue'
import { localDateTime, recordId } from './healthRecords.js'

const medications = ref([])
const medicineChoices = ref([])
const catalogError = ref(false)
const loading = ref(true)
const authorized = ref(false)
const locked = ref(false)
const loadError = ref(false)
const passcode = ref('')
const unlocking = ref(false)
const unlockError = ref('')
const reload = ref(0)
const loadingDraft = ref(false)
const draft = ref(null)
const formError = ref('')
const editor = ref(null)
const today = ref(localTime().medicationDate)
let dateTimer
let medicationRequest

function localTime() {
  const [medicationDate, medicationTime] = localDateTime().split('T')
  return { medicationDate, medicationTime }
}

const timeText = record => record.medicationTime?.slice(0, 5) || '未记录时间'
const todayRecords = computed(() => medications.value.filter(record => record.medicationDate === today.value))
const latestToday = computed(() => todayRecords.value[0])
const medicineById = computed(() => new Map(medicineChoices.value.map(row => [row.id, row])))
const selectedMedicine = computed(() => medicineById.value.get(draft.value?.medicineId))
const historicalMedicine = computed(() => {
  if (!draft.value?.revision || medicineById.value.has(draft.value.originalMedicineId)) return null
  return { id: draft.value.originalMedicineId, name: draft.value.historicalName + '（历史记录）' }
})
const canSave = computed(() => Boolean(draft.value
  && (selectedMedicine.value || (draft.value.revision && draft.value.medicineId === draft.value.originalMedicineId))
  && draft.value.medicationDate && draft.value.medicationTime))

const days = computed(() => {
  const grouped = new Map()
  for (const record of medications.value) {
    if (!grouped.has(record.medicationDate)) grouped.set(record.medicationDate, [])
    grouped.get(record.medicationDate).push(record)
  }
  return [...grouped.entries()]
})

watch(reload, async (_, __, onCleanup) => {
  const controller = new AbortController()
  medicationRequest = controller
  onCleanup(() => controller.abort())
  loading.value = true
  locked.value = false
  loadError.value = false
  catalogError.value = false
  medications.value = []
  medicineChoices.value = []
  try {
    const rows = await listMedications(controller.signal)
    if (!controller.signal.aborted) {
      medications.value = rows
      authorized.value = true
    }
    try {
      const choices = await listMedicineChoices(controller.signal)
      if (!controller.signal.aborted) medicineChoices.value = choices
    } catch (error) {
      if (!controller.signal.aborted) {
        if (error.status === 401) lockHealth()
        else catalogError.value = true
      }
    }
  } catch (error) {
    if (!controller.signal.aborted) {
      if (error.status === 401) lockHealth(authorized.value)
      else loadError.value = true
    }
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

function updateToday() {
  today.value = localTime().medicationDate
}

function onVisible() {
  if (document.visibilityState !== 'visible') return
  updateToday()
  if (!locked.value && !loading.value && !draft.value && !loadingDraft.value) reload.value++
}

onMounted(() => {
  dateTimer = window.setInterval(updateToday, 30_000)
  document.addEventListener('visibilitychange', onVisible)
})
onUnmounted(() => {
  window.clearInterval(dateTimer)
  document.removeEventListener('visibilitychange', onVisible)
})

async function unlock() {
  if (unlocking.value || !passcode.value.trim()) return
  unlocking.value = true
  unlockError.value = ''
  try {
    await unlockHealth(passcode.value)
    passcode.value = ''
    reload.value++
  } catch (error) {
    unlockError.value = error.status === 401 ? '口令不正确，请重新输入。'
      : error.status === 429 ? '尝试次数过多，请稍后再试。' : '验证失败，请稍后重试。'
  } finally {
    unlocking.value = false
  }
}

async function openEditor(record = null, repeat = false) {
  if (draft.value || loadingDraft.value) return
  const editing = record && !repeat
  const linked = record?.medicineId && medicineById.value.has(record.medicineId) ? record.medicineId : ''
  const originalMedicineId = editing ? (record.medicineId || 'legacy-record') : ''
  updateToday()
  draft.value = {
    id: editing ? record.id : recordId(),
    revision: editing ? record.revision : 0,
    ...(editing ? {
      medicationDate: record.medicationDate,
      medicationTime: record.medicationTime?.slice(0, 5) || '',
    } : localTime()),
    medicineId: editing ? originalMedicineId : linked,
    originalMedicineId,
    historicalName: editing ? record.medicationName : '',
    dosage: record?.dosage || '',
    frequency: record?.frequency || '',
    notes: editing ? record.notes || '' : '',
  }
  formError.value = ''
  await nextTick()
  editor.value?.scrollIntoView({ block: 'nearest' })
}

function chooseMedicine(id) {
  const medicine = medicineById.value.get(id)
  if (medicine && draft.value) {
    draft.value.dosage = medicine.defaultDosage || ''
    draft.value.frequency = medicine.defaultFrequency || ''
  }
}

const medicineLabel = medicine => [medicine.name, medicine.specification, medicine.manufacturer].filter(Boolean).join(' · ')

function useCurrentTime() {
  Object.assign(draft.value, localTime())
  updateToday()
}

function closeEditor() {
  draft.value = null
  formError.value = ''
}

function lockHealth(expired = true) {
  medicationRequest?.abort()
  medications.value = []
  medicineChoices.value = []
  authorized.value = false
  loading.value = false
  locked.value = true
  unlockError.value = expired ? '授权已失效，请重新输入口令。' : ''
}

function mutationError(error) {
  if (error.status === 401) {
    lockHealth()
    return
  }
  if (error.status === 409 || error.status === 404) {
    reload.value++
    return '记录已更新或不存在，请重新打开后操作。'
  }
  return error.message || '操作失败，请重试。'
}

async function save() {
  if (!canSave.value || loadingDraft.value) return
  loadingDraft.value = true
  formError.value = ''
  const { id, originalMedicineId, historicalName, medicineId, ...data } = draft.value
  try {
    await saveMedication(id, { ...data, medicineId: medicineId === 'legacy-record' ? null : medicineId })
    ElMessage.success(data.revision ? '服药记录已更新' : '已记录本次服药')
    closeEditor()
    updateToday()
    reload.value++
  } catch (error) {
    formError.value = mutationError(error) || ''
  } finally {
    loadingDraft.value = false
  }
}

async function remove(record) {
  if (draft.value || loadingDraft.value) return
  loadingDraft.value = true
  try {
    await ElMessageBox.confirm(
      `删除 ${record.medicationDate} ${timeText(record)} 的「${record.medicationName}」服药记录？`,
      '删除服药记录', { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    loadingDraft.value = false
    return
  }
  try {
    await deleteMedication(record.id, record.revision)
    ElMessage.success('服药记录已删除')
    reload.value++
  } catch (error) {
    const message = mutationError(error)
    if (message) ElMessage.error(message)
  } finally {
    loadingDraft.value = false
  }
}
</script>

<template>
  <div class="health-page">
    <RouterLink class="text-link" :to="{ name: 'hub' }"><ArrowLeft :size="17" />站点导航</RouterLink>
    <header class="health-header">
      <div class="header-title">
        <span class="health-icon"><HeartPulse :size="29" :stroke-width="1.6" /></span>
        <div>
          <h1>健康档案</h1>
          <p>个人健康记录</p>
        </div>
      </div>
      <span class="private-label"><LockKeyhole :size="15" /> 私人档案</span>
    </header>

    <section v-if="loading && !authorized" class="notice-panel" role="status">正在加载健康档案…</section>
    <section v-else-if="locked" class="unlock-panel" aria-labelledby="health-unlock-title">
      <span class="panel-icon"><LockKeyhole :size="25" :stroke-width="1.6" /></span>
      <h2 id="health-unlock-title">验证访问口令</h2>
      <p>验证成功后，可在授权有效期内查看和管理健康档案。</p>
      <form @submit.prevent="unlock">
        <label for="health-passcode">健康档案口令</label>
        <ElInput id="health-passcode" v-model="passcode" type="password" show-password maxlength="72"
          autocomplete="off" placeholder="请输入口令" />
        <p v-if="unlockError" class="unlock-error" role="alert">{{ unlockError }}</p>
        <ElButton type="primary" native-type="submit" :loading="unlocking" :disabled="!passcode.trim()">
          查看档案
        </ElButton>
      </form>
    </section>
    <section v-else-if="loadError && !authorized" class="notice-panel" role="alert">
      档案加载失败。<ElButton text @click="reload++">重新加载</ElButton>
    </section>
    <template v-else>
    <HealthStatusPanel @unauthorized="lockHealth" />
    <section v-if="loading" class="notice-panel" role="status">正在加载药历…</section>
    <section v-else-if="loadError" class="notice-panel" role="alert">
      药历加载失败。<ElButton text @click="reload++">重新加载</ElButton>
    </section>
    <section v-else class="medications" aria-labelledby="medications-heading">
      <header class="section-header">
        <div class="section-title">
          <span class="section-icon"><Pill :size="22" :stroke-width="1.7" /></span>
          <div>
            <h2 id="medications-heading">药历</h2>
            <p>每次服药单独记录</p>
          </div>
        </div>
        <ElButton text :disabled="!!draft || loadingDraft" aria-label="刷新药历" @click="reload++"><RefreshCw :size="16" />刷新</ElButton>
      </header>

      <div class="today-overview">
        <div class="today-total">
          <p><CalendarDays :size="17" /> 今日服药记录 · {{ today.slice(5).replace('-', '/') }}</p>
          <strong>{{ todayRecords.length }} <small>次</small></strong>
        </div>
        <div v-if="latestToday" class="latest-dose">
          <span>今日最近一次</span>
          <strong><Clock :size="17" /> {{ timeText(latestToday) }}</strong>
          <p>{{ latestToday.medicationName }}<span v-if="latestToday.dosage"> · {{ latestToday.dosage }}</span></p>
        </div>
        <p v-else class="no-dose">今天暂无服药记录</p>
        <ElButton class="add-medication" type="primary" :disabled="!!draft || loadingDraft" @click="openEditor()">
          <Plus :size="19" /> 记一次服药
        </ElButton>
      </div>

      <form v-if="draft" ref="editor" class="medication-form" @submit.prevent="save">
        <header class="form-heading">
          <h3>{{ draft.revision ? '编辑服药记录' : '记一次服药' }}</h3>
          <ElButton text :disabled="loadingDraft" @click="useCurrentTime"><Clock :size="16" />使用当前时间</ElButton>
        </header>
        <div class="form-grid">
          <label class="full-field">选择药品
            <ElSelect v-model="draft.medicineId" filterable placeholder="搜索并选择已登记药品" :disabled="loadingDraft" @change="chooseMedicine">
              <ElOption v-if="historicalMedicine" :label="historicalMedicine.name" :value="historicalMedicine.id" />
              <ElOption v-for="medicine in medicineChoices" :key="medicine.id" :value="medicine.id" :label="medicineLabel(medicine)" />
            </ElSelect>
          </label>
          <p v-if="catalogError" class="full-field form-error">药品目录加载失败，请刷新药历后重试。</p>
          <p v-else-if="!medicineChoices.length && !draft.revision" class="full-field catalog-notice">
            药品目录暂无已启用的药品。<RouterLink class="text-link" :to="{ name: 'admin-health' }">前往药品管理</RouterLink>
          </p>
          <div v-if="selectedMedicine" class="full-field selected-medicine">
            <img v-if="selectedMedicine.image" :src="medicineAttachmentUrl(selectedMedicine.id, 'image')" alt="药品图片" />
            <div>
              <strong>{{ selectedMedicine.name }}</strong>
              <p v-if="selectedMedicine.specification || selectedMedicine.manufacturer">{{ [selectedMedicine.specification, selectedMedicine.manufacturer].filter(Boolean).join(' · ') }}</p>
              <p v-if="selectedMedicine.notes">{{ selectedMedicine.notes }}</p>
              <a v-if="selectedMedicine.leaflet" class="text-link" :href="medicineAttachmentUrl(selectedMedicine.id, 'leaflet')" target="_blank" rel="noopener">下载说明书</a>
            </div>
          </div>
          <label>服药日期
            <input v-model="draft.medicationDate" type="date" required :disabled="loadingDraft" />
          </label>
          <label>服药时间
            <input v-model="draft.medicationTime" type="time" required :disabled="loadingDraft" />
          </label>
          <label>剂量（选填）
            <ElInput v-model="draft.dosage" placeholder="例如，1 片" maxlength="120" :disabled="loadingDraft" />
          </label>
          <label>用法频次（选填）
            <ElInput v-model="draft.frequency" placeholder="例如：医嘱中的每日次数" maxlength="120" :disabled="loadingDraft" />
          </label>
          <label class="full-field">备注（选填）
            <ElInput v-model="draft.notes" type="textarea" :rows="2" maxlength="2000" :disabled="loadingDraft" />
          </label>
        </div>
        <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
        <div class="form-actions">
          <ElButton :disabled="loadingDraft" @click="closeEditor">取消</ElButton>
          <ElButton type="primary" native-type="submit" :disabled="!canSave" :loading="loadingDraft">
            {{ draft.revision ? '保存修改' : '保存服药记录' }}
          </ElButton>
        </div>
      </form>

      <div v-if="!days.length" class="empty-state">
        <span class="panel-icon"><CalendarDays :size="28" :stroke-width="1.35" /></span>
        <h3>暂无药历</h3>
        <p>点击「记一次服药」，记录药品与实际服用时间。</p>
      </div>
      <ol v-else class="timeline">
        <li v-for="[date, items] in days" :key="date" class="timeline-day" :class="{ 'is-today': date === today }">
          <div class="date-label">
            <strong v-if="date === today">今天</strong>
            <time :datetime="date">{{ date.replaceAll('-', ' / ') }}</time>
          </div>
          <div class="day-medications">
            <article v-for="record in items" :key="record.id" class="medication-card">
              <div class="medication-heading">
                <time v-if="record.medicationTime" class="dose-time" :datetime="`${date}T${record.medicationTime}`">{{ timeText(record) }}</time>
                <span v-else class="unknown-time">未记录时间</span>
                <h3>{{ record.medicationName }}</h3>
              </div>
              <dl v-if="record.dosage || record.frequency" class="medication-details">
                <div v-if="record.dosage"><dt>剂量</dt><dd>{{ record.dosage }}</dd></div>
                <div v-if="record.frequency"><dt>频次</dt><dd>{{ record.frequency }}</dd></div>
              </dl>
              <p v-if="record.notes" class="medication-notes">{{ record.notes }}</p>
              <a v-if="medicineById.get(record.medicineId)?.leaflet" class="text-link medicine-leaflet"
                :href="medicineAttachmentUrl(record.medicineId, 'leaflet')" target="_blank" rel="noopener">说明书</a>
              <div class="record-actions">
                <ElButton text :disabled="!!draft || loadingDraft" :aria-label="`再记一次 ${record.medicationName} ${timeText(record)}`"
                  @click="openEditor(record, true)"><RotateCcw :size="15" /> 再记一次</ElButton>
                <ElButton text :disabled="!!draft || loadingDraft" :aria-label="`编辑 ${record.medicationName} ${timeText(record)}`"
                  @click="openEditor(record)"><Pencil :size="15" /> 编辑</ElButton>
                <ElButton type="danger" text :disabled="!!draft || loadingDraft" :aria-label="`删除 ${record.medicationName} ${timeText(record)}`"
                  @click="remove(record)"><Trash2 :size="15" /> 删除</ElButton>
              </div>
            </article>
          </div>
        </li>
      </ol>
    </section>
    </template>
  </div>
</template>

<style scoped>
.health-page { max-width: 940px; margin: 0 auto; padding: 32px 0 64px; }
.health-header { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 28px 0 24px; }
.header-title, .section-title { display: flex; align-items: center; gap: 14px; min-width: 0; }
.health-icon, .section-icon, .panel-icon { display: grid; place-items: center; flex: 0 0 auto; color: var(--color-accent); background: var(--color-accent-soft); }
.health-icon { width: 58px; height: 58px; border-radius: 16px; }
.health-header h1 { font-size: clamp(30px, 5vw, 42px); letter-spacing: -.02em; }
.health-header p, .section-title p { margin-top: 5px; color: var(--color-muted); font-size: 14px; }
.private-label { display: inline-flex; align-items: center; gap: 6px; white-space: nowrap; font-size: 13px; color: var(--color-muted); }
.medications, .unlock-panel, .notice-panel { background: var(--color-surface); border: 1px solid var(--color-border); border-radius: var(--radius-card); }
.notice-panel { padding: 32px; color: var(--color-muted); text-align: center; }
.unlock-panel { max-width: 470px; margin: 12px auto 0; padding: 32px; }
.panel-icon { width: 60px; height: 60px; border-radius: 50%; margin-bottom: 16px; }
.unlock-panel h2 { font-size: 23px; }
.unlock-panel p { margin-top: 8px; font-size: 14px; color: var(--color-muted); }
.unlock-panel form { display: grid; gap: 10px; margin-top: 24px; }
.unlock-panel label { font-size: 14px; font-weight: 700; }
.unlock-panel :deep(.el-input__wrapper) { min-height: 42px; }
.unlock-panel .el-button { min-height: 42px; margin-top: 4px; }
.unlock-panel .unlock-error { margin: 0; color: var(--el-color-danger); }
.section-header { padding: 22px 26px; display: flex; align-items: center; justify-content: space-between; gap: 12px; border-bottom: 1px solid var(--color-border); }
.section-icon { width: 43px; height: 43px; border-radius: 11px; }
.section-title h2 { font-size: 23px; }
.today-overview { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto; align-items: center; gap: 18px; padding: 20px; margin: 20px 26px 0; background: var(--color-accent-soft); border-radius: 10px; }
.today-total p { display: flex; align-items: center; gap: 7px; font-size: 13px; color: var(--color-accent); }
.today-total > strong { display: block; margin-top: 3px; font-size: 34px; font-variant-numeric: tabular-nums; line-height: 1.1; color: var(--color-accent); }
.today-total small { font-size: 14px; }
.latest-dose { min-width: 0; border-left: 1px solid var(--color-border); padding-left: 18px; }
.latest-dose > span, .latest-dose p, .no-dose { color: var(--color-muted); font-size: 13px; overflow-wrap: anywhere; }
.latest-dose strong { display: flex; align-items: center; gap: 6px; margin: 3px 0; font-size: 20px; font-variant-numeric: tabular-nums; }
.add-medication { min-height: 42px; }
.medication-form { display: grid; gap: 16px; margin: 16px 26px 0; padding: 20px; border: 1px solid var(--color-border); border-radius: 10px; }
.form-heading, .form-actions { display: flex; gap: 8px; align-items: center; justify-content: space-between; flex-wrap: wrap; }
.form-heading h3 { font-size: 18px; }
.form-actions { justify-content: flex-end; }
.form-actions .el-button { margin: 0; min-height: 40px; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.form-grid label { display: grid; gap: 6px; min-width: 0; font-size: 13px; font-weight: 650; }
.full-field { grid-column: 1 / -1; }
.form-grid input[type="date"], .form-grid input[type="time"] { width: 100%; min-width: 0; height: 38px; padding: 6px 10px; border: 1px solid var(--color-border); border-radius: 4px; background: var(--color-surface); color: var(--color-text); }
.form-grid :deep(.el-input__wrapper) { min-height: 38px; }
.form-error { font-size: 14px; color: var(--el-color-danger); }
.catalog-notice { color: var(--color-muted); font-size: 13px; }
.selected-medicine { display: flex; align-items: center; gap: 12px; padding: 12px; border: 1px solid var(--color-border); background: var(--color-bg); border-radius: 7px; overflow-wrap: anywhere; }
.selected-medicine img { width: 72px; height: 72px; flex: 0 0 auto; object-fit: contain; border-radius: 5px; }
.selected-medicine div { min-width: 0; }
.selected-medicine p { color: var(--color-muted); font-size: 13px; margin-top: 3px; white-space: pre-wrap; }
.medicine-leaflet { margin-top: 7px; font-size: 13px; }
.empty-state { display: grid; justify-items: center; text-align: center; padding: 64px 20px 72px; }
.empty-state h3 { font-size: 19px; }
.empty-state p { color: var(--color-muted); font-size: 14px; margin-top: 7px; }
.timeline { list-style: none; padding: 22px 26px 30px; }
.timeline-day { display: grid; grid-template-columns: 138px minmax(0, 1fr); }
.date-label { display: grid; align-content: start; gap: 3px; padding-top: 14px; font-size: 14px; color: var(--color-muted); font-variant-numeric: tabular-nums; }
.date-label strong { color: var(--color-accent); }
.day-medications { display: grid; gap: 10px; padding: 0 0 22px 22px; border-left: 1px solid var(--color-border); position: relative; }
.day-medications::before { content: ''; position: absolute; top: 19px; left: -5px; width: 9px; height: 9px; background: var(--color-accent); border-radius: 50%; }
.timeline-day:last-child .day-medications { padding-bottom: 0; }
.medication-card { padding: 15px 18px; border: 1px solid var(--color-border); border-radius: 8px; overflow-wrap: anywhere; }
.is-today .medication-card { border-left: 3px solid var(--color-accent); }
.medication-heading { display: flex; align-items: baseline; flex-wrap: wrap; gap: 5px 13px; }
.dose-time { color: var(--color-accent); font-size: 23px; font-weight: 750; font-variant-numeric: tabular-nums; }
.unknown-time { font-size: 13px; color: var(--color-muted); }
.medication-card h3 { font-size: 17px; }
.medication-details { display: flex; flex-wrap: wrap; gap: 8px 24px; margin: 12px 0 0; font-size: 14px; }
.medication-details div { display: flex; flex-wrap: wrap; gap: 5px 8px; min-width: 0; }
.medication-details dt { color: var(--color-muted); }
.medication-details dd { margin: 0; min-width: 0; }
.medication-notes { margin-top: 9px; color: var(--color-muted); white-space: pre-wrap; font-size: 14px; }
.record-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 4px; margin-top: 12px; border-top: 1px solid var(--color-border); padding-top: 6px; }
.record-actions .el-button { margin: 0; min-height: 32px; }
@media (max-width: 620px) {
  .health-page { padding-top: 22px; }
  .health-header { padding-block: 22px; }
  .health-icon { width: 46px; height: 46px; border-radius: 12px; }
  .health-icon svg { width: 24px; }
  .private-label { gap: 4px; font-size: 12px; }
  .section-header, .timeline { padding-inline: 16px; }
  .today-overview { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); margin: 16px 16px 0; padding: 14px; gap: 12px; }
  .today-total p { align-items: flex-start; font-size: 12px; }
  .today-total > strong { font-size: 30px; }
  .latest-dose { padding-left: 12px; }
  .add-medication { grid-column: 1 / -1; min-height: 44px; }
  .medication-form { margin: 12px 16px 0; padding: 14px; }
  .form-actions { display: grid; grid-template-columns: 1fr 1fr; }
  .unlock-panel { padding: 24px; }
  .timeline-day { grid-template-columns: minmax(0, 1fr); gap: 8px; }
  .date-label { display: flex; gap: 8px; padding: 2px 0 0 12px; }
  .day-medications { padding-left: 12px; }
  .medication-card { padding: 12px; }
  .record-actions { justify-content: flex-start; }
  .record-actions .el-button { min-height: 40px; padding-inline: 7px; }
}
@media (max-width: 350px) {
  .header-title { gap: 8px; }
  .private-label { font-size: 11px; }
}
</style>
