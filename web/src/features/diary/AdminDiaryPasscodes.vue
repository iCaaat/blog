<script setup>
import { onMounted, ref } from 'vue'
import { KeyRound, Trash2 } from '@lucide/vue'
import { ElButton, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import { listPasscodes, createPasscode, deletePasscode } from './diaryApi.js'

const rows = ref([])
const label = ref('')
const passcode = ref('')
const loading = ref(true)
const saving = ref(false)
const issue = ref('')
async function refresh() {
  loading.value = true
  issue.value = ''
  try {
    rows.value = await listPasscodes()
  } catch {
    issue.value = '口令列表加载失败，请重试。'
  } finally {
    loading.value = false
  }
}

async function create() {
  if (saving.value || !label.value.trim() || passcode.value.length < 6) return
  saving.value = true
  try {
    await createPasscode({ label: label.value.trim(), passcode: passcode.value })
    ElMessage.success('口令已创建，请将口令转告阅读者。')
    label.value = ''
    passcode.value = ''
    await refresh()
  } catch (error) {
    ElMessage.error(error.message || '创建失败，请重试。')
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('删除后，该口令及其已有的阅读授权立即失效。', '删除口令', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  saving.value = true
  try {
    await deletePasscode(row.id)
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
      <h1><KeyRound :size="25" /> 日记口令</h1>
      <p>访客使用任一有效口令即可阅读 3 天。删除口令后对应的阅读授权立即失效。</p>
    </header>
    <form class="create-panel" @submit.prevent="create">
      <label>备注<ElInput v-model="label" maxlength="80" placeholder="例如，家人或朋友" :disabled="saving" /></label>
      <label>阅读口令<ElInput v-model="passcode" type="password" show-password maxlength="72" autocomplete="new-password" placeholder="至少 6 个字符" :disabled="saving" /></label>
      <ElButton native-type="submit" type="primary" :loading="saving" :disabled="loading || !!issue || !label.trim() || passcode.length < 6">添加口令</ElButton>
      <p>请妥善保存新建口令，创建后只能查看备注。</p>
    </form>
    <div v-if="loading" role="status" class="status">正在加载口令…</div>
    <div v-else-if="issue" role="alert" class="status">{{ issue }} <ElButton text @click="refresh">重试</ElButton></div>
    <div v-else-if="!rows.length" class="status">尚无阅读口令，访客无法进入日记。</div>
    <ul v-else class="code-list">
      <li v-for="row in rows" :key="row.id">
        <div><strong>{{ row.label }}</strong><time :datetime="row.createdAt">{{ row.createdAt.replace('T', ' ').slice(0, 16) }}</time></div>
        <ElButton type="danger" text :disabled="saving" :aria-label="`删除口令 ${row.label}`" @click="remove(row)"><Trash2 :size="16" /> 删除</ElButton>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.passcodes { max-width: 760px; }
header h1 { display: flex; align-items: center; gap: 10px; font-size: 26px; }
header p, .create-panel p, .status { color: var(--color-muted); font-size: 14px; line-height: 1.6; }
header p { margin-top: 10px; }
.create-panel { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto; align-items: end; gap: 14px; border: 1px solid var(--color-border); background: var(--color-surface); padding: 20px; margin-block: 26px; border-radius: var(--radius-card); }
.create-panel label { min-width: 0; display: grid; gap: 7px; font-size: 14px; }
.create-panel p { grid-column: 1 / -1; font-size: 12px; }
.code-list { padding: 0; list-style: none; }
.code-list li { display: flex; gap: 12px; align-items: center; justify-content: space-between; border-bottom: 1px solid var(--color-border); padding: 14px 2px; }
.code-list li div { min-width: 0; display: grid; gap: 4px; overflow-wrap: anywhere; }
.code-list time { color: var(--color-muted); font-size: 12px; }
@media (max-width: 600px) {
  .create-panel { grid-template-columns: 1fr; padding: 16px; }
  .create-panel > .el-button { min-height: 44px; }
}
</style>
