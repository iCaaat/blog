<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { Download, HeartPulse, Image, FileText, Pill, Plus, Search, Trash2 } from '@lucide/vue'
import { ElButton, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import { RouterLink } from 'vue-router'
import { adminFilesApi } from '../files/adminFilesApi.js'
import { saveFileDownload } from '../files/filePresentation.js'
import { useImagePreview } from '../files/useImagePreview.js'
import { listMedicines, removeMedicineAttachment, saveMedicine, uploadMedicineAttachment } from './adminMedicineApi.js'
import { recordId } from './healthRecords.js'

const rows = ref([])
const query = ref('')
const loading = ref(true)
const busy = ref(false)
const progress = ref(null)
const error = ref('')
const selected = ref(null)
const draft = ref(null)
let controller

const visibleRows = computed(() => {
  const term = query.value.trim().toLowerCase()
  return rows.value.filter(row => !term || [row.name, row.specification, row.manufacturer].some(value => value?.toLowerCase().includes(term)))
})
const imagePreview = useImagePreview(() => selected.value?.image ? [selected.value.image.id] : [])
const draftFrom = row => ({
  name: row?.name || '', specification: row?.specification || '', manufacturer: row?.manufacturer || '',
  defaultDosage: row?.defaultDosage || '', defaultFrequency: row?.defaultFrequency || '', notes: row?.notes || '',
  active: row?.active ?? true, revision: row?.revision || 0,
})
const dirty = computed(() => draft.value && JSON.stringify(draft.value) !== JSON.stringify(draftFrom(selected.value)))
const canAttach = computed(() => selected.value?.revision && !dirty.value && !busy.value)

async function refresh() {
  controller?.abort()
  controller = new AbortController()
  const request = controller
  loading.value = true
  error.value = ''
  try {
    const result = await listMedicines(request.signal)
    if (!request.signal.aborted) rows.value = result
  } catch (failure) {
    if (!request.signal.aborted) error.value = failure.message || '药品目录加载失败'
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}
onMounted(refresh)
onUnmounted(() => controller?.abort())

function begin(row = null) {
  if (busy.value) return
  if (dirty.value && !window.confirm('当前药品信息尚未保存，是否放弃修改？')) return
  selected.value = row || { id: recordId(), revision: 0 }
  draft.value = draftFrom(row)
  error.value = ''
}

function updateRow(row) {
  rows.value = [...rows.value.filter(item => item.id !== row.id), row]
    .sort((a, b) => Number(b.active) - Number(a.active) || a.name.localeCompare(b.name, 'zh-CN'))
  selected.value = row
  draft.value = draftFrom(row)
}

async function persist() {
  if (!draft.value?.name.trim() || busy.value) return
  busy.value = true
  error.value = ''
  try {
    updateRow(await saveMedicine(selected.value.id, draft.value))
    ElMessage.success('药品信息已保存')
  } catch (failure) {
    error.value = failure.message || '保存失败'
  } finally {
    busy.value = false
  }
}

async function upload(kind, event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file || !canAttach.value) return
  busy.value = true
  progress.value = 0
  error.value = ''
  try {
    updateRow(await uploadMedicineAttachment(selected.value.id, kind, selected.value.revision, file,
      value => { progress.value = value }))
    ElMessage.success('附件已上传')
  } catch (failure) {
    error.value = failure.message || '上传失败'
  } finally {
    busy.value = false
    progress.value = null
  }
}

async function remove(kind) {
  if (!canAttach.value) return
  try {
    await ElMessageBox.confirm('确定移除该附件？', '移除药品附件',
      { confirmButtonText: '移除', cancelButtonText: '取消', type: 'warning' })
  } catch { return }
  busy.value = true
  error.value = ''
  try {
    updateRow(await removeMedicineAttachment(selected.value.id, kind, selected.value.revision))
    ElMessage.success('附件已移除')
  } catch (failure) {
    error.value = failure.message || '移除失败'
  } finally {
    busy.value = false
  }
}

async function download(file) {
  try {
    saveFileDownload(await adminFilesApi.download(file.id), file.name)
  } catch (failure) {
    ElMessage.error(failure.message || '附件下载失败')
  }
}
</script>

<template>
  <section class="admin-health">
    <header class="page-header">
      <div><h1><HeartPulse :size="25" />健康档案管理</h1><p>管理药品目录和相关说明资料。</p></div>
      <RouterLink class="text-link" :to="{ name: 'health' }">查看健康档案</RouterLink>
    </header>
    <section class="catalog-panel">
      <header class="catalog-header">
        <div><h2><Pill :size="21" />药品管理</h2><p>药历可从已启用的药品中选择。</p></div>
        <ElButton type="primary" :disabled="busy" @click="begin()"><Plus :size="17" />新增药品</ElButton>
      </header>
      <div class="catalog-layout">
        <aside class="medicine-list">
          <ElInput v-model="query" clearable placeholder="搜索药品、规格或厂家"><template #prefix><Search :size="15" /></template></ElInput>
          <p v-if="loading" class="muted">正在加载药品…</p>
          <p v-else-if="!visibleRows.length" class="muted">暂无匹配的药品</p>
          <ul v-else>
            <li v-for="row in visibleRows" :key="row.id">
              <button type="button" :disabled="busy" :class="{ current: selected?.id === row.id }" @click="begin(row)">
                <div><strong>{{ row.name }}</strong><small v-if="row.specification || row.manufacturer">{{ [row.specification, row.manufacturer].filter(Boolean).join(' · ') }}</small></div>
                <span :class="{ inactive: !row.active }">{{ row.active ? '已启用' : '已停用' }}</span>
              </button>
            </li>
          </ul>
        </aside>
        <div class="medicine-editor">
          <p v-if="error" role="alert" class="form-error">{{ error }} <ElButton v-if="!draft" text @click="refresh">重试</ElButton></p>
          <div v-if="!draft" class="editor-empty">
            <Pill :size="30" /><h3>选择药品或新增一项</h3><p>药品资料保存后，便可上传图片和说明书。</p>
          </div>
          <template v-else>
            <form class="medicine-form" @submit.prevent="persist">
              <h3>{{ selected.revision ? '编辑药品' : '新增药品' }}</h3>
              <div class="fields">
                <label class="wide">药品名称<ElInput v-model="draft.name" maxlength="200" placeholder="请输入药品名称" :disabled="busy" /></label>
                <label>规格（选填）<ElInput v-model="draft.specification" maxlength="160" :disabled="busy" /></label>
                <label>厂家（选填）<ElInput v-model="draft.manufacturer" maxlength="200" :disabled="busy" /></label>
                <label>常用剂量（选填）<ElInput v-model="draft.defaultDosage" maxlength="120" :disabled="busy" /></label>
                <label>用法频次（选填）<ElInput v-model="draft.defaultFrequency" maxlength="120" :disabled="busy" /></label>
                <label class="wide">备注（选填）<ElInput v-model="draft.notes" type="textarea" :rows="3" maxlength="2000" :disabled="busy" /></label>
                <label class="wide enabled-field"><input v-model="draft.active" type="checkbox" :disabled="busy" />启用药品（可在药历中选择）</label>
              </div>
              <ElButton type="primary" native-type="submit" :loading="busy" :disabled="!draft.name.trim() || (!dirty && !!selected.revision)">保存药品信息</ElButton>
            </form>
            <section class="attachments">
              <h3>药品附件</h3>
              <p v-if="!canAttach" class="muted">{{ busy ? '正在处理…' : '请先保存药品信息，再维护附件。' }}</p>
              <div v-if="progress !== null" class="upload-progress" role="status">上传进度 {{ progress ?? '处理中' }}%</div>
              <div class="attachment-grid">
                <article v-for="item in [{ kind: 'image', title: '药品图片', icon: Image, accept: 'image/png,image/jpeg,image/gif' }, { kind: 'leaflet', title: '说明书', icon: FileText, accept: 'application/pdf,image/png,image/jpeg,image/gif' }]" :key="item.kind" class="attachment-card">
                  <h4><component :is="item.icon" :size="18" />{{ item.title }}</h4>
                  <img v-if="item.kind === 'image' && selected.image && imagePreview.resolve(selected.image.id)" :src="imagePreview.resolve(selected.image.id)" alt="药品图片" />
                  <p class="attachment-name">{{ selected[item.kind]?.name || '未上传' }}</p>
                  <label class="upload-label" :class="{ disabled: !canAttach }">
                    {{ selected[item.kind] ? '更换附件' : '上传附件' }}
                    <input type="file" :accept="item.accept" :disabled="!canAttach" :aria-label="'上传' + item.title" @change="upload(item.kind, $event)" />
                  </label>
                  <div v-if="selected[item.kind]" class="attachment-actions">
                    <ElButton text @click="download(selected[item.kind])"><Download :size="15" />下载</ElButton>
                    <ElButton type="danger" text :disabled="!canAttach" @click="remove(item.kind)"><Trash2 :size="15" />移除</ElButton>
                  </div>
                </article>
              </div>
            </section>
          </template>
        </div>
      </div>
    </section>
  </section>
</template>

<style scoped>
.admin-health { min-width: 0; }
.page-header { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin-bottom: 22px; }
.page-header h1, .catalog-header h2 { display: flex; align-items: center; gap: 10px; }
.page-header h1 { font-size: 26px; }
.page-header p, .catalog-header p { color: var(--color-muted); font-size: 14px; margin-top: 6px; }
.catalog-panel { border: 1px solid var(--color-border); background: var(--color-surface); border-radius: var(--radius-card); overflow: hidden; }
.catalog-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 18px; border-bottom: 1px solid var(--color-border); }
.catalog-header h2 { font-size: 19px; }
.catalog-layout { display: grid; grid-template-columns: minmax(210px, 30%) minmax(0, 1fr); }
.medicine-list { padding: 15px; border-right: 1px solid var(--color-border); }
.medicine-list ul { list-style: none; padding: 0; margin-top: 12px; display: grid; gap: 6px; }
.medicine-list li button { display: flex; justify-content: space-between; align-items: center; gap: 8px; width: 100%; border: 0; background: transparent; color: var(--color-text); text-align: left; padding: 10px; border-radius: 7px; cursor: pointer; }
.medicine-list li button.current, .medicine-list li button:hover { background: var(--color-accent-soft); }
.medicine-list li div { min-width: 0; display: grid; gap: 4px; overflow-wrap: anywhere; }
.medicine-list li small { color: var(--color-muted); font-size: 12px; }
.medicine-list li span { color: var(--color-accent); font-size: 12px; white-space: nowrap; }
.medicine-list li span.inactive { color: var(--color-muted); }
.medicine-editor { padding: 20px; min-width: 0; }
.editor-empty { display: grid; justify-items: center; gap: 9px; padding: 50px 12px; color: var(--color-muted); text-align: center; }
.editor-empty svg { color: var(--color-accent); }
.editor-empty h3 { color: var(--color-text); }
.medicine-form { display: grid; gap: 15px; justify-items: start; }
.fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 13px; width: 100%; }
.fields label { display: grid; gap: 6px; min-width: 0; font-size: 14px; }
.fields .enabled-field { display: flex; align-items: center; gap: 8px; }
.enabled-field input { width: 17px; height: 17px; accent-color: var(--color-accent); }
.wide { grid-column: 1 / -1; }
.attachments { margin-top: 24px; padding-top: 18px; border-top: 1px solid var(--color-border); }
.attachment-grid { display: grid; grid-template-columns: repeat(2, minmax(0,1fr)); gap: 12px; margin-top: 12px; }
.attachment-card { border: 1px solid var(--color-border); border-radius: 9px; padding: 12px; min-width: 0; }
.attachment-card h4 { display: flex; align-items: center; gap: 7px; margin: 0 0 9px; }
.attachment-card img { width: 100%; height: 120px; object-fit: contain; border-radius: 6px; background: var(--color-bg); }
.attachment-name, .muted { color: var(--color-muted); font-size: 13px; margin: 9px 0; overflow-wrap: anywhere; }
.attachment-actions { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 7px; }
.attachment-actions .el-button { margin: 0; }
.upload-label { display: inline-flex; position: relative; padding: 6px 11px; border: 1px solid var(--color-border); color: var(--color-accent); border-radius: 5px; cursor: pointer; font-size: 13px; overflow: hidden; }
.upload-label input { position: absolute; inset: 0; opacity: 0; cursor: pointer; width: 100%; }
.upload-label.disabled { color: var(--color-muted); opacity: .65; cursor: default; }
.upload-label:focus-within { outline: 2px solid var(--color-accent); }
.form-error { color: var(--el-color-danger); margin-bottom: 12px; font-size: 14px; }
.upload-progress { color: var(--color-accent); font-size: 13px; }
@media (max-width: 760px) {
  .catalog-layout { grid-template-columns: 1fr; }
  .medicine-list { border-right: 0; border-bottom: 1px solid var(--color-border); }
  .medicine-list ul { max-height: 220px; overflow-y: auto; }
  .page-header { align-items:flex-start; }
  .medicine-editor { padding: 15px; }
}
@media (max-width: 410px) {
  .page-header h1 { font-size: 22px; }
  .fields, .attachment-grid { grid-template-columns: 1fr; }
}
</style>
