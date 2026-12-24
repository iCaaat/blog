<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ArrowUpRight, CheckCircle2, KeyRound, PlugZap, Settings2 } from '@lucide/vue'
import { ElButton, ElInput, ElSwitch } from 'element-plus'
import { RouterLink } from 'vue-router'
import { adminSession } from '../admin/adminSession.js'

const saved = ref(null)
const form = reactive({
  enabled: false, baseUrl: '', modelName: '', apiType: 'CHAT_COMPLETIONS',
  apiKey: '', useEnvironmentKey: false, revision: 0,
})
const loading = ref(true)
const busy = ref('')
const issue = ref('')
const notice = ref('')
const elapsedMs = ref(null)
const keySources = { DATABASE: '数据库加密保存', ENVIRONMENT: '服务器或本地配置', NONE: '尚未配置' }
const changed = computed(() => saved.value && (
  ['enabled', 'baseUrl', 'modelName', 'apiType'].some(key => form[key] !== saved.value[key])
  || !!form.apiKey.trim() || form.useEnvironmentKey
))
const canSave = computed(() => saved.value && form.baseUrl.trim() && form.modelName.trim()
  && (!form.apiKey.trim() || saved.value.encryptionReady))

function apply(config) {
  saved.value = config
  Object.assign(form, {
    enabled: config.enabled, baseUrl: config.baseUrl, modelName: config.modelName,
    apiType: config.apiType, revision: config.revision, apiKey: '', useEnvironmentKey: false,
  })
  elapsedMs.value = null
}

async function load() {
  loading.value = true
  issue.value = ''
  notice.value = ''
  try {
    apply(await adminSession.request('/admin/ai/config'))
  } catch (error) {
    issue.value = error.message || '配置加载失败'
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!canSave.value || busy.value) return
  busy.value = 'save'
  issue.value = ''
  notice.value = ''
  try {
    apply(await adminSession.request('/admin/ai/config', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...form, baseUrl: form.baseUrl.trim(), modelName: form.modelName.trim() }),
    }))
    notice.value = '配置已保存并生效'
  } catch (error) {
    issue.value = error.message || '配置保存失败'
  } finally {
    busy.value = ''
  }
}

async function test() {
  if (!saved.value?.enabled || changed.value || busy.value) return
  busy.value = 'test'
  issue.value = ''
  notice.value = ''
  elapsedMs.value = null
  try {
    const result = await adminSession.request('/admin/ai/test', { method: 'POST' })
    elapsedMs.value = result.elapsedMs
  } catch (error) {
    issue.value = error.message || '连接测试失败'
  } finally {
    busy.value = ''
  }
}

onMounted(load)
</script>

<template>
  <section class="ai-settings">
    <header class="heading">
      <div>
        <h1>AI 配置管理</h1>
        <p>统一管理云模型连接和接口类型。</p>
      </div>
      <RouterLink class="text-link" :to="{ name: 'learning' }">AI 学习 <ArrowUpRight :size="16" /></RouterLink>
    </header>
    <p v-if="loading" class="muted">正在读取配置…</p>
    <p v-if="issue" class="feedback error" role="alert">{{ issue }}</p>
    <ElButton v-if="!saved && !loading" @click="load">重新加载</ElButton>

    <form v-if="saved" class="settings-panel" @submit.prevent="save">
      <div class="panel-heading">
        <div class="panel-title"><Settings2 :size="20" /><h2>模型连接</h2></div>
        <label class="switch-label"><ElSwitch v-model="form.enabled" :disabled="!!busy" aria-label="启用 AI 模型" /> {{ form.enabled ? '已启用' : '已停用' }}</label>
      </div>
      <fieldset :disabled="!!busy" class="fields">
        <label for="ai-url">Base URL
          <ElInput id="ai-url" v-model="form.baseUrl" maxlength="500" placeholder="https://api.openai.com/v1" />
        </label>
        <label for="ai-model">模型名称
          <ElInput id="ai-model" v-model="form.modelName" maxlength="160" placeholder="gpt-4o-mini" />
        </label>
        <fieldset class="api-choice">
          <legend>接口类型</legend>
          <label v-for="choice in [{ value: 'CHAT_COMPLETIONS', label: 'Chat Completions', path: '/chat/completions' }, { value: 'RESPONSES', label: 'Responses', path: '/responses' }]" :key="choice.value"
            class="api-option" :class="{ selected: form.apiType === choice.value }">
            <input v-model="form.apiType" type="radio" name="api-type" :value="choice.value" />
            <span><strong>{{ choice.label }}</strong><small>{{ choice.path }}</small></span>
          </label>
        </fieldset>
      </fieldset>

      <div class="key-section">
        <div class="panel-title"><KeyRound :size="19" /><h2>API Key</h2></div>
        <div class="key-status">
          <span>当前来源</span><strong>{{ keySources[saved.keySource] }}</strong>
        </div>
        <label for="ai-key">填写或更换 Key
          <ElInput id="ai-key" v-model="form.apiKey" type="password" autocomplete="new-password" maxlength="4096"
            placeholder="留空保留现有 Key" :disabled="!saved.encryptionReady || form.useEnvironmentKey || !!busy" />
        </label>
        <p v-if="!saved.encryptionReady" class="muted">请先在服务器配置 BLOG_AI_CONFIG_MASTER_KEY，再新增或更换 Key。</p>
        <p v-else class="muted">Key 加密保存。建议通过 HTTPS 或 SSH 隧道填写。</p>
        <label v-if="saved.keySource === 'DATABASE'" class="environment-key">
          <input v-model="form.useEnvironmentKey" type="checkbox" :disabled="!!busy" @change="form.apiKey = ''" />
          改用服务器或本地提供的 Key
        </label>
      </div>
      <div class="save-actions">
        <ElButton native-type="submit" type="primary" :loading="busy === 'save'" :disabled="!canSave || !changed || !!busy">保存配置</ElButton>
        <ElButton native-type="button" :disabled="!!busy" @click="load">重新读取</ElButton>
        <p v-if="notice" class="success" role="status">{{ notice }}</p>
        <p v-else-if="changed" class="muted">有尚未保存的修改</p>
      </div>
    </form>

    <section v-if="saved" class="settings-panel connection">
      <div>
        <div class="panel-title"><PlugZap :size="20" /><h2>连接测试</h2></div>
        <p class="muted">向已保存的模型发送一条简短请求，可能产生少量 API 费用。</p>
        <p v-if="elapsedMs !== null" class="success result" role="status"><CheckCircle2 :size="17" /> 连接成功 · {{ elapsedMs }} ms</p>
      </div>
      <ElButton :disabled="!saved.enabled || !!changed || !!busy" :loading="busy === 'test'" @click="test">测试连接</ElButton>
    </section>
  </section>
</template>

<style scoped>
.ai-settings { max-width: 800px; min-width: 0; }
.heading, .panel-heading, .panel-title, .key-status, .connection { display: flex; align-items: center; gap: 12px; }
.heading { justify-content: space-between; flex-wrap: wrap; margin-bottom: 24px; }
.heading h1 { font-size: clamp(24px, 4vw, 34px); margin: 0 0 5px; }
.heading p, .muted { color: var(--color-muted); font-size: 13px; }
.settings-panel { background: var(--color-surface); border: 1px solid var(--color-border); border-radius: var(--radius-card); padding: clamp(18px, 4vw, 28px); margin-bottom: 16px; }
.panel-heading { justify-content: space-between; flex-wrap: wrap; border-bottom: 1px solid var(--color-border); padding-bottom: 17px; margin-bottom: 20px; }
.panel-title svg { color: var(--color-accent); flex-shrink: 0; }
.panel-title h2 { font-size: 17px; margin: 0; }
.switch-label { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.fields, .api-choice { border: 0; padding: 0; margin: 0; min-width: 0; }
.fields, .key-section { display: grid; gap: 17px; }
.fields > label, .key-section > label:not(.environment-key) { display: grid; gap: 8px; font-size: 14px; font-weight: 650; }
.api-choice { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.api-choice legend { font-size: 14px; font-weight: 650; margin-bottom: 9px; }
.api-option { display: flex; align-items: flex-start; gap: 10px; padding: 13px; border: 1px solid var(--color-border); border-radius: 8px; cursor: pointer; min-width: 0; }
.api-option.selected { background: var(--color-accent-soft); border-color: var(--color-accent); }
.api-option input, .environment-key input { accent-color: var(--color-accent); margin: 4px 0 0; }
.api-option span { min-width: 0; }
.api-option strong { display: block; font-size: 14px; overflow-wrap: anywhere; }
.api-option small { display: block; color: var(--color-muted); margin-top: 4px; font-family: var(--font-code); font-size: 11px; overflow-wrap: anywhere; }
.key-section { border-top: 1px solid var(--color-border); margin-top: 24px; padding-top: 22px; gap: 11px; }
.key-status { flex-wrap: wrap; color: var(--color-muted); font-size: 13px; }
.key-status strong { color: var(--color-accent); }
.environment-key { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.save-actions { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 24px; }
.save-actions .el-button { margin: 0; }
.success { color: var(--color-accent); font-size: 13px; }
.feedback { border: 1px solid var(--color-border); border-radius: 8px; padding: 12px; margin-bottom: 16px; overflow-wrap: anywhere; }
.error { color: var(--el-color-danger); }
.connection { justify-content: space-between; flex-wrap: wrap; }
.connection .muted { margin: 9px 0 0; }
.result { display: flex; align-items: center; gap: 6px; margin-top: 12px; }
@media (max-width: 480px) {
  .api-choice { grid-template-columns: 1fr; }
  .connection { align-items: flex-start; }
}
</style>
