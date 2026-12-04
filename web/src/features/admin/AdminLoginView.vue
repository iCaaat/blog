<script setup>
import { ArrowLeft, BookOpen, LockKeyhole, UserRound } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { RouterLink } from 'vue-router'

const cover = `${import.meta.env.BASE_URL}images/mountain-lake.jpg`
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
          <p class="login-note">仅供界面预览</p>

          <div class="login-fields">
            <label>
              <span>账号</span>
              <ElInput placeholder="输入账号" readonly>
                <template #prefix><UserRound :size="16" aria-hidden="true" /></template>
              </ElInput>
            </label>
            <label>
              <span>密码</span>
              <ElInput type="password" placeholder="输入密码" readonly>
                <template #prefix><LockKeyhole :size="16" aria-hidden="true" /></template>
              </ElInput>
            </label>
            <ElButton type="primary" disabled>登录</ElButton>
          </div>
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
.login-fields label { display: grid; gap: 5px; font-size: 14px; font-weight: 700; }
.login-fields :deep(.el-input__wrapper) { min-height: 38px; }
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
