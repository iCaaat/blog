<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { KeyRound } from '@lucide/vue'
import { ElButton, ElDialog, ElInput, ElMessage } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import { adminSession } from './adminSession'

const router = useRouter()
const open = ref(false)
const pending = ref(false)
const current = ref('')
const next = ref('')
const confirmation = ref('')
const problem = ref('')

function reset() {
  current.value = next.value = confirmation.value = problem.value = ''
}

async function submit() {
  if (pending.value) return
  if (!current.value.trim()) return problem.value = '请输入当前密码。'
  if (!next.value.trim() || Array.from(next.value).length < 12 || new TextEncoder().encode(next.value).length > 72) {
    problem.value = '新密码至少需要 12 个字符，且不能超过 72 个 UTF-8 字节。'
    return
  }
  if (next.value === current.value) return problem.value = '新密码不能与当前密码相同。'
  if (next.value !== confirmation.value) return problem.value = '两次输入的新密码不一致。'
  pending.value = true
  problem.value = ''
  try {
    await adminSession.changePassword(current.value, next.value)
  } catch (error) {
    problem.value = {
      400: '请检查密码长度，并使用与当前密码不同的新密码。',
      401: '登录已失效，请重新登录。',
      403: '只有管理员可以修改密码。',
      409: '账号已更新，请重新登录。',
      422: '当前密码不正确，请重新输入。',
    }[error.status] || '未能确认修改结果，请检查网络后重新登录。'
    return
  } finally {
    pending.value = false
  }
  reset()
  open.value = false
  ElMessage.success('密码已修改，所有设备均需重新登录。')
  const blocked = await router.replace({ name: 'admin-login' })
  if (blocked) ElMessage.warning('请先复制未保存的内容，再重新登录。')
}
</script>

<template>
  <button type="button" class="text-link change" @click="open = true">
    <KeyRound :size="15" aria-hidden="true" /> 修改密码
  </button>
  <ElDialog v-model="open" title="修改密码" width="min(420px, calc(100vw - 32px))" append-to-body
    :show-close="!pending" :close-on-click-modal="false" :close-on-press-escape="!pending" destroy-on-close @closed="reset">
    <form class="password-form" @submit.prevent="submit">
      <p>修改后，所有设备都需要重新登录。请先保存正在编辑的内容。</p>
      <label>当前密码
        <ElInput v-model="current" :disabled="pending" type="password" autocomplete="current-password" show-password />
      </label>
      <label>新密码
        <ElInput v-model="next" :disabled="pending" type="password" autocomplete="new-password" show-password
          placeholder="至少 12 个字符，最多 72 字节" />
      </label>
      <label>确认新密码
        <ElInput v-model="confirmation" :disabled="pending" type="password" autocomplete="new-password" show-password />
      </label>
      <p v-if="problem" role="alert">{{ problem }}</p>
      <div class="actions">
        <ElButton :disabled="pending" @click="open = false">取消</ElButton>
        <ElButton native-type="submit" type="primary" :loading="pending">确认修改</ElButton>
      </div>
    </form>
  </ElDialog>
</template>

<style scoped>
button.change { background: transparent; border: 0; padding: 0; font-size: 14px; cursor: pointer; }
.password-form { display: grid; gap: 16px; color: var(--color-text); }
.password-form label { display: grid; gap: 6px; font-weight: 650; }
p { font-size: 13px; color: var(--color-muted); }
[role="alert"] { color: var(--el-color-danger); }
.actions { display: flex; justify-content: flex-end; }
.actions :deep(.el-button--primary) { --el-button-text-color: var(--color-on-accent); }
@media (max-width: 480px) { button.change { font-size: 12px; } }
</style>
