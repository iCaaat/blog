<script setup>
import { ArrowLeft, BookOpen, LockKeyhole, UserRound } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import { ref } from 'vue'
import { adminSession } from './adminSession'
import { adminDestination } from './adminDestination.js'

const cover = `${import.meta.env.BASE_URL}images/mountain-lake.jpg`
const route = useRoute()
const router = useRouter()
const username = ref('')
const password = ref('')
const remember = ref(false)
const loading = ref(false)
const errorMessage = ref('')

async function login() {
  if (loading.value || !username.value.trim() || !password.value) return
  loading.value = true
  errorMessage.value = ''
  try {
    await adminSession.login(username.value.trim(), password.value, remember.value)
    await router.replace(adminDestination(router, route.query.redirect))
  } catch (error) {
    errorMessage.value = error.message || '登录失败，请稍后重试'
  } finally { loading.value = false }
}
</script>

<template>
  <main class="login-page">
    <div class="login-container">
      <RouterLink class="text-link" :to="{ name: 'home' }">
        <ArrowLeft :size="16" aria-hidden="true" /> 返回博客
      </RouterLink>

      <div class="login-card">
        <section class="login-details" aria-labelledby="login-heading">
          <span class="login-icon"><BookOpen :size="23" aria-hidden="true" /></span>
          <h1 id="login-heading">管理区登录</h1>
          <p class="login-note">登录后进入文章管理和其他私人模块</p>

          <form class="login-fields" @submit.prevent="login">
            <label>
              <span>账号</span>
              <ElInput v-model="username" placeholder="输入账号" autocomplete="username">
                <template #prefix><UserRound :size="16" aria-hidden="true" /></template>
              </ElInput>
            </label>
            <label>
              <span>密码</span>
              <ElInput v-model="password" type="password" placeholder="输入密码" autocomplete="current-password" show-password>
                <template #prefix><LockKeyhole :size="16" aria-hidden="true" /></template>
              </ElInput>
            </label>
            <label class="remember-login">
              <input v-model="remember" type="checkbox" :disabled="loading" />
              <span>记住登录</span>
            </label>
            <div class="login-feedback" aria-live="polite">
              <p v-if="errorMessage" role="alert">{{ errorMessage }}</p>
            </div>
            <ElButton native-type="submit" type="primary" :loading="loading" :disabled="!username.trim() || !password">登录</ElButton>
          </form>
        </section>
        <div class="login-cover">
          <img :src="cover" alt="" />
          <span>山间来信</span>
        </div>
      </div>
    </div>
  </main>
</template>

<style scoped>
.login-page { display: grid; place-items: center; min-height: 100vh; padding: 26px 16px; }
.login-container { width: min(850px, 100%); }
.login-container > .text-link { margin-bottom: 16px; }
.login-card {
  display: grid;
  grid-template-columns: minmax(0, .95fr) minmax(0, 1.05fr);
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.login-details { padding: clamp(23px, 4.5vw, 48px); }
.login-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  margin-bottom: 18px;
  border-radius: var(--radius-brand);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.login-details h1 { font-size: clamp(25px, 3.8vw, 39px); }
.login-note { margin-top: 5px; font-size: 14px; color: var(--color-muted); }
.login-fields { display: grid; gap: 13px; margin-top: 21px; }
.login-fields label:not(.remember-login) { display: grid; gap: 5px; font-size: 14px; font-weight: 700; }
.remember-login {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 44px;
  width: fit-content;
  padding-right: 16px;
  cursor: pointer;
  font-size: 14px;
  touch-action: manipulation;
  user-select: none;
}
.remember-login input {
  appearance: auto;
  accent-color: var(--color-accent);
  width: 20px;
  height: 20px;
  margin: 0;
  cursor: pointer;
}
.remember-login input:focus-visible { outline: 2px solid var(--color-accent); outline-offset: 3px; }
.login-fields :deep(.el-input__wrapper) { min-height: 38px; }
.login-feedback {
  block-size: 2.8em;
  min-width: 0;
  overflow: auto;
  overflow-wrap: anywhere;
  color: var(--el-color-danger);
  font-size: 13px;
  line-height: 1.4;
}
.login-fields > .el-button {
  --el-button-disabled-bg-color: var(--color-accent-soft);
  --el-button-disabled-border-color: var(--color-border);
  --el-button-disabled-text-color: var(--color-muted);
  margin-top: 4px;
}
.login-cover { position: relative; min-height: 100%; background: var(--color-image-placeholder); }
.login-cover img { position: absolute; inset: 0; height: 100%; object-fit: cover; }
.login-cover::after {
  position: absolute;
  inset: 50% 0 0;
  background: linear-gradient(transparent, rgb(14 29 24 / 77%));
  content: '';
}
.login-cover span {
  position: absolute;
  z-index: 1;
  inset: auto 24px 22px;
  color: #fff;
  font: 750 26px/1.3 var(--font-heading);
  letter-spacing: .12em;
}

@media (max-width: 600px) {
  .login-card { grid-template-columns: 1fr; }
  .login-cover { order: -1; min-height: 145px; }
  .login-cover span { inset: auto 16px 12px; font-size: 20px; }
}
</style>
