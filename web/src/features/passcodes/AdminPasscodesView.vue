<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { KeyRound, Pencil, Trash2 } from '@lucide/vue'
import { ElButton, ElDialog, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import PasscodeDuration from './PasscodeDuration.vue'
import { listPasscodes, createPasscode, updateValidity, deletePasscode, readTodoSyncStatus, rotateTodoSyncToken, revokeTodoSyncToken } from './passcodeApi.js'

const sections = [
  { id: 'diary', label: '日记口令', empty: '尚无阅读口令，访客无法进入日记。' },
  { id: 'health', label: '健康档案口令', empty: '尚无访问口令，访客无法查看健康档案。' },
  { id: 'todo', label: '待办事项口令', empty: '尚无访问口令，访客无法访问待办事项。' },
  { id: 'steam', label: 'Steam 口令', empty: '尚无访问口令，访客无法访问 Steam 游戏库。' },
]
const scope = ref(sections[0].id)
const section = computed(() => sections.find(item => item.id === scope.value))
const rows = ref([])
const draft = reactive({ label: '', passcode: '', amount: 3, unit: 24 })
const edit = reactive({ id: '', label: '', amount: 3, unit: 24, originalHours: 72 })
const editOpen = ref(false)
const loading = ref(true)
const saving = ref(false)
const issue = ref('')
const todoSync = ref(null)
const todoSyncBusy = ref(false)
const issuedToken = ref('')
const serverOrigin = typeof window !== 'undefined' ? window.location.origin : ''
const hours = form => form.amount * form.unit
const valid = form => Number.isInteger(hours(form)) && hours(form) >= 1 && hours(form) <= 8760

function durationText(value) {
  const days = Math.floor(value / 24)
  const remainder = value % 24
  return [days ? days + ' 天' : '', remainder ? remainder + ' 小时' : ''].filter(Boolean).join(' ')
}

async function refresh() {
  loading.value = true
  issue.value = ''
  try {
    rows.value = await listPasscodes(scope.value)
  } catch (error) {
    rows.value = []
    issue.value = error.message || '口令列表加载失败，请重试。'
  } finally {
    loading.value = false
  }
}

async function refreshTodoSync() {
  try {
    todoSync.value = await readTodoSyncStatus()
  } catch {
    todoSync.value = null
  }
}

async function rotateSync() {
  todoSyncBusy.value = true
  try {
    const result = await rotateTodoSyncToken()
    issuedToken.value = result.token
    await refreshTodoSync()
    ElMessage.success('已生成新的桌面端同步令牌，请立即复制保存')
  } catch (error) {
    ElMessage.error(error.message || '生成同步令牌失败')
  } finally {
    todoSyncBusy.value = false
  }
}

async function revokeSync() {
  try {
    await ElMessageBox.confirm('吊销后，桌面端 Todo.exe 需要重新配置令牌才能继续同步。', '吊销同步令牌', {
      confirmButtonText: '吊销', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  todoSyncBusy.value = true
  try {
    await revokeTodoSyncToken()
    issuedToken.value = ''
    await refreshTodoSync()
    ElMessage.success('已吊销同步令牌')
  } catch (error) {
    ElMessage.error(error.message || '吊销失败')
  } finally {
    todoSyncBusy.value = false
  }
}

async function copyText(text, label) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success(`已复制${label}`)
  } catch {
    ElMessage.warning('浏览器不支持自动复制，请手动选择复制')
  }
}

async function selectScope(id) {
  if (id === scope.value || loading.value || saving.value || editOpen.value) return
  scope.value = id
  rows.value = []
  issuedToken.value = ''
  draft.label = ''
  draft.passcode = ''
  draft.amount = 3
  draft.unit = 24
  await refresh()
  if (id === 'todo') await refreshTodoSync()
}

async function create() {
  if (loading.value || saving.value || !draft.label.trim() || draft.passcode.length < 6 || !valid(draft)) return
  saving.value = true
  try {
    await createPasscode(scope.value, {
      label: draft.label.trim(), passcode: draft.passcode, validityHours: hours(draft),
    })
    ElMessage.success('口令已创建')
    Object.assign(draft, { label: '', passcode: '', amount: 3, unit: 24 })
    await refresh()
  } catch (error) {
    ElMessage.error(error.message || '创建失败，请重试。')
  } finally {
    saving.value = false
  }
}

function openEdit(row) {
  const unit = row.validityHours % 24 === 0 ? 24 : 1
  Object.assign(edit, {
    id: row.id, label: row.label, amount: row.validityHours / unit, unit,
    originalHours: row.validityHours,
  })
  editOpen.value = true
}

async function saveValidity() {
  if (saving.value || !valid(edit) || hours(edit) === edit.originalHours) return
  saving.value = true
  try {
    await updateValidity(scope.value, edit.id, hours(edit))
    editOpen.value = false
    ElMessage.success('有效期已更新，已有授权已撤销')
    await refresh()
  } catch (error) {
    ElMessage.error(error.message || '更新失败，请重试。')
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('删除后，该口令及其已有授权立即失效。', '删除口令', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  saving.value = true
  try {
    await deletePasscode(scope.value, row.id)
    ElMessage.success('口令已删除')
    await refresh()
  } catch (error) {
    ElMessage.error(error.message || '删除失败，请重试。')
  } finally {
    saving.value = false
  }
}

onMounted(refresh)
</script>

<template>
  <section class="passcodes">
    <header>
      <h1><KeyRound :size="25" /> 口令管理</h1>
      <p>按业务设置阅读口令和验证后的有效期。</p>
    </header>
    <nav class="scope-tabs" aria-label="口令分类">
      <button v-for="item in sections" :key="item.id" type="button"
        :aria-current="scope === item.id ? 'page' : undefined"
        :disabled="loading || saving || editOpen" @click="selectScope(item.id)">
        {{ item.label }}
      </button>
    </nav>

    <form class="create-panel" @submit.prevent="create">
      <label>备注<ElInput v-model="draft.label" maxlength="80" placeholder="例如，家人或朋友" :disabled="saving" /></label>
      <label>阅读口令<ElInput v-model="draft.passcode" type="password" show-password maxlength="72"
        autocomplete="new-password" placeholder="至少 6 个字符" :disabled="saving" /></label>
      <label>授权有效期<PasscodeDuration v-model:amount="draft.amount" v-model:unit="draft.unit" :disabled="saving" /></label>
      <ElButton class="create-button" native-type="submit" type="primary" :loading="saving"
        :disabled="loading || !!issue || !draft.label.trim() || draft.passcode.length < 6 || !valid(draft)">
        添加口令
      </ElButton>
      <p>输入正确口令后开始计时。创建后请自行保存口令。</p>
    </form>

    <div v-if="loading" role="status" class="status">正在加载口令…</div>
    <div v-else-if="issue" role="alert" class="status">{{ issue }} <ElButton text @click="refresh">重试</ElButton></div>
    <div v-else-if="!rows.length" class="status">{{ section.empty }}</div>
    <ul v-else class="code-list">
      <li v-for="row in rows" :key="row.id">
        <div class="code-info">
          <strong>{{ row.label }}</strong>
          <time :datetime="row.createdAt">{{ row.createdAt.replace('T', ' ').slice(0, 16) }}</time>
        </div>
        <span class="code-duration">{{ durationText(row.validityHours) }}</span>
        <div class="code-actions">
          <ElButton text :disabled="saving" :aria-label="`调整有效期 ${row.label}`" @click="openEdit(row)">
            <Pencil :size="15" /> 有效期
          </ElButton>
          <ElButton type="danger" text :disabled="saving" :aria-label="`删除口令 ${row.label}`" @click="remove(row)">
            <Trash2 :size="16" /> 删除
          </ElButton>
        </div>
      </li>
    </ul>

    <section v-if="scope === 'todo'" class="sync-card" aria-labelledby="todo-sync-heading">
      <div class="sync-head">
        <div>
          <h2 id="todo-sync-heading">桌面端 Todo 云同步</h2>
          <p>兼容 Windows 桌面端 <code>Todo.exe</code> 的自托管同步协议 v1，与网页版共用同一份数据与版本号。</p>
        </div>
        <div class="sync-actions">
          <ElButton type="primary" :loading="todoSyncBusy" @click="rotateSync">
            {{ todoSync?.tokenConfigured ? '轮换同步令牌' : '生成同步令牌' }}
          </ElButton>
          <ElButton v-if="todoSync?.tokenConfigured" type="danger" text :disabled="todoSyncBusy" @click="revokeSync">
            吊销
          </ElButton>
        </div>
      </div>
      <dl v-if="todoSync" class="sync-meta">
        <div><dt>服务器地址</dt><dd><code>{{ serverOrigin }}</code></dd></div>
        <div><dt>用户 ID</dt><dd><code>{{ todoSync.userId }}</code></dd></div>
        <div><dt>云端版本</dt><dd>v{{ todoSync.version }}（历史快照 {{ todoSync.historyCount }} 份）</dd></div>
        <div><dt>令牌状态</dt><dd>{{ todoSync.tokenConfigured && todoSync.enabled ? '已启用' : '未配置 / 已吊销' }}</dd></div>
      </dl>
      <div v-if="issuedToken" class="token-box" role="status">
        <p>请立即复制保存（关闭或刷新页面后不再显示明文）：</p>
        <div class="token-row">
          <code>{{ issuedToken }}</code>
          <ElButton size="small" @click="copyText(issuedToken, '同步令牌')">复制令牌</ElButton>
        </div>
      </div>
    </section>

    <ElDialog v-model="editOpen" title="调整授权有效期" width="min(420px, calc(100vw - 36px))"
      :close-on-click-modal="!saving">
      <div class="edit-panel">
        <p>{{ edit.label }}</p>
        <PasscodeDuration v-model:amount="edit.amount" v-model:unit="edit.unit" :disabled="saving" />
        <p>保存新时长后，使用该口令的读者需要重新输入。</p>
      </div>
      <template #footer>
        <ElButton :disabled="saving" @click="editOpen = false">取消</ElButton>
        <ElButton type="primary" :loading="saving" :disabled="!valid(edit) || hours(edit) === edit.originalHours"
          @click="saveValidity">保存</ElButton>
      </template>
    </ElDialog>
  </section>
</template>

<style scoped>
.passcodes { max-width: 900px; }
header h1 { display: flex; align-items: center; gap: 10px; font-size: 26px; }
header p, .create-panel p, .status, .edit-panel p { color: var(--color-muted); font-size: 14px; line-height: 1.6; }
header p { margin-top: 10px; }
.scope-tabs { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 24px; border-bottom: 1px solid var(--color-border); }
.scope-tabs button { padding: 9px 16px; background: transparent; border: 0; border-bottom: 2px solid transparent; cursor: pointer; color: var(--color-muted); }
.scope-tabs button[aria-current] { color: var(--color-accent); font-weight: 700; border-color: var(--color-accent); }
.create-panel { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) minmax(180px, 1fr); align-items: end; gap: 14px; border: 1px solid var(--color-border); background: var(--color-surface); padding: 20px; margin-block: 20px; border-radius: var(--radius-card); }
.create-panel label { min-width: 0; display: grid; gap: 7px; font-size: 14px; }
.create-button { justify-self: start; }
.create-panel p { grid-column: 1 / -1; font-size: 12px; }
.code-list { padding: 0; list-style: none; }
.code-list li { display: grid; grid-template-columns: minmax(0, 1fr) minmax(110px, auto) auto; gap: 12px; align-items: center; border-bottom: 1px solid var(--color-border); padding: 14px 2px; }
.code-info { min-width: 0; display: grid; gap: 4px; overflow-wrap: anywhere; }
.code-list time { color: var(--color-muted); font-size: 12px; }
.code-duration { color: var(--color-accent); font-size: 13px; }
.code-actions { display: flex; flex-wrap: wrap; gap: 4px; }
.code-actions .el-button { margin: 0; }
.edit-panel { display: grid; gap: 12px; }
.sync-card { margin-top: 28px; padding: 20px; border: 1px solid var(--color-border); border-radius: var(--radius-card); background: var(--color-surface); display: grid; gap: 14px; }
.sync-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; flex-wrap: wrap; }
.sync-head h2 { font-size: 18px; }
.sync-head p { margin-top: 4px; font-size: 13px; color: var(--color-muted); }
.sync-actions { display: flex; gap: 6px; align-items: center; }
.sync-meta { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px 16px; margin: 0; font-size: 13px; }
.sync-meta dt { color: var(--color-muted); font-size: 12px; }
.sync-meta dd { margin: 2px 0 0; overflow-wrap: anywhere; }
.token-box { padding: 12px; border-radius: 8px; border: 1px solid var(--color-accent); background: var(--color-accent-soft); display: grid; gap: 8px; font-size: 13px; }
.token-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.token-row code { flex: 1; min-width: 180px; word-break: break-all; }
@media (max-width: 680px) {
  .create-panel { grid-template-columns: 1fr; padding: 16px; }
  .create-button { width: 100%; min-height: 44px; }
  .code-list li { grid-template-columns: minmax(0, 1fr) auto; gap: 8px; }
  .code-actions { grid-column: 1 / -1; }
  .sync-meta { grid-template-columns: 1fr; }
}
</style>
