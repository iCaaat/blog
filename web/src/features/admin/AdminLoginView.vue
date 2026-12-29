<script setup>
import { ArrowLeft, LockKeyhole, UserRound } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import { ref } from 'vue'
import { adminSession } from './adminSession'
import { adminDestination } from './adminDestination.js'
import { appearance } from '../../composables/useAppearance'
import { SITE_BRAND_NAME, SITE_BRAND_SUBTITLE } from '../../config/appearance'
import AppearanceSettings from '../appearance/AppearanceSettings.vue'
import ValleyLandscapeArt from '../home/components/ValleyLandscapeArt.vue'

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
  <main class="login-page" :class="[`theme--${appearance.theme}`]">
    <div class="ambient-backdrop" aria-hidden="true">
      <span class="aura-orb aura-orb--emerald" />
      <span class="aura-orb aura-orb--amber" />
    </div>

    <div class="login-container">
      <div class="login-topbar">
        <RouterLink class="back-pill" :to="{ name: 'home' }">
          <ArrowLeft :size="15" aria-hidden="true" />
          <span>返回博客</span>
        </RouterLink>
        <AppearanceSettings compact />
      </div>

      <div class="aurora-card login-card">
        <section class="login-details" aria-labelledby="login-heading">
          <div class="login-brand">
            <span class="prism-mark" aria-hidden="true">
              <svg viewBox="0 0 28 28" width="20" height="20" fill="none">
                <rect x="3.5" y="3.5" width="21" height="21" rx="7" stroke="currentColor" stroke-width="1.75" />
                <circle cx="14" cy="14" r="4.5" fill="currentColor" />
              </svg>
            </span>
            <span class="login-brand-tag">{{ SITE_BRAND_NAME }} · 管理区</span>
          </div>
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

        <div class="login-cover" aria-hidden="true">
          <div class="login-art-layer">
            <ValleyLandscapeArt :theme="appearance.theme" />
          </div>
          <div class="login-cover-overlay">
            <span class="cover-brand-name">{{ SITE_BRAND_NAME }}</span>
            <span class="cover-brand-sub">{{ SITE_BRAND_SUBTITLE }}</span>
          </div>
        </div>
      </div>
    </div>
  </main>
</template>

<style scoped>
.login-page {
  position: relative;
  isolation: isolate;
  display: grid;
  place-items: center;
  min-height: 100vh;
  padding: 28px 16px;
}

.ambient-backdrop {
  position: fixed;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
  z-index: -1;
}

.aura-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(110px);
  transition: background-color 0.8s ease;
}

.aura-orb--emerald {
  top: -110px;
  left: -4%;
  width: min(640px, 65vw);
  height: 440px;
  background: color-mix(in srgb, var(--color-accent) 20%, transparent);
}

.aura-orb--amber {
  bottom: -100px;
  right: -6%;
  width: min(560px, 58vw);
  height: 440px;
  background: color-mix(in srgb, var(--aurora-gold) 18%, transparent);
}

.login-container {
  width: min(880px, 100%);
}

.login-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.back-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  background: var(--glass-bg, var(--color-surface));
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border: 1px solid var(--glass-border, var(--color-border));
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 600;
  transition: color 0.2s ease, border-color 0.2s ease;
}

.back-pill:hover {
  color: var(--color-text);
  border-color: var(--color-accent);
}

.login-card {
  display: grid;
  grid-template-columns: minmax(0, .95fr) minmax(0, 1.05fr);
  overflow: hidden;
  border-radius: var(--bento-radius, var(--radius-card));
}

.login-details {
  padding: clamp(24px, 4.5vw, 48px);
}

.login-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 18px;
}

.prism-mark {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 11px;
  color: var(--color-accent);
  background: color-mix(in srgb, var(--color-accent) 14%, var(--color-accent-soft));
  border: 1px solid color-mix(in srgb, var(--color-accent) 32%, transparent);
  box-shadow: 0 0 16px color-mix(in srgb, var(--color-accent) 22%, transparent);
}

.login-brand-tag {
  padding: 4px 11px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--color-accent);
  background: var(--color-accent-soft);
}

.login-details h1 { font-size: clamp(25px, 3.8vw, 36px); }
.login-note { margin-top: 6px; font-size: 14px; color: var(--color-muted); }
.login-fields { display: grid; gap: 13px; margin-top: 22px; }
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
  width: 18px;
  height: 18px;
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

.login-cover {
  position: relative;
  min-height: 100%;
  background: var(--color-image-placeholder);
  overflow: hidden;
}

.login-art-layer {
  position: absolute;
  inset: 0;
}

.login-cover::after {
  position: absolute;
  inset: 38% 0 0;
  background: linear-gradient(transparent, rgb(8 20 18 / 82%));
  content: '';
  pointer-events: none;
}

.login-cover-overlay {
  position: absolute;
  z-index: 1;
  inset: auto 26px 24px;
  display: grid;
  gap: 4px;
  color: #f6fbf8;
}

.cover-brand-name {
  font: 750 28px/1.25 var(--font-heading);
  letter-spacing: 0.12em;
}

.cover-brand-sub {
  font-size: 13px;
  color: rgb(236 247 241 / 82%);
  letter-spacing: 0.06em;
}

@media (max-width: 640px) {
  .login-card { grid-template-columns: 1fr; }
  .login-cover { order: -1; min-height: 164px; }
  .login-cover-overlay { inset: auto 18px 14px; }
  .cover-brand-name { font-size: 22px; }
  .cover-brand-sub { font-size: 12px; }
}
</style>
