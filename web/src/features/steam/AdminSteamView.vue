<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ArrowUpRight, CheckCircle2, Gamepad2, Globe, KeyRound, PlugZap, XCircle } from '@lucide/vue'
import { ElButton, ElInput, ElSwitch } from 'element-plus'
import 'element-plus/es/components/switch/style/css'
import { RouterLink } from 'vue-router'
import { readAdminSteamConfig, saveAdminSteamConfig, testAdminSteamConnection } from './steamApi.js'
import { STEAM_REGIONS, formatDateTimeShort } from './steamUtils.js'

const saved = ref(null)
const form = reactive({
  enabled: false,
  accountInput: '',
  defaultRegion: 'CN',
  proxyUrl: '',
  apiKey: '',
  clearApiKey: false,
  itadApiKey: '',
  clearItadApiKey: false,
  revision: 0,
})
const loading = ref(true)
const busy = ref('')
const issue = ref('')
const notice = ref('')
const testResult = ref(null)

const keySources = {
  DATABASE: '数据库加密保存',
  ENVIRONMENT: '服务器或环境变量',
  NONE: '尚未配置',
}

const changed = computed(() => saved.value && (
  form.enabled !== saved.value.enabled
  || form.accountInput.trim() !== (saved.value.vanityInput || saved.value.steamId || '')
  || form.defaultRegion !== saved.value.defaultRegion
  || form.proxyUrl.trim() !== (saved.value.proxyUrl || '')
  || Boolean(form.apiKey.trim())
  || form.clearApiKey
  || Boolean(form.itadApiKey.trim())
  || form.clearItadApiKey
))

const canSave = computed(() => {
  if (!saved.value) return false
  if ((form.apiKey.trim() || form.itadApiKey.trim()) && !saved.value.encryptionReady) return false
  return true
})

function apply(config) {
  saved.value = config
  Object.assign(form, {
    enabled: config.enabled,
    accountInput: config.vanityInput || config.steamId || '',
    defaultRegion: config.defaultRegion || 'CN',
    proxyUrl: config.proxyUrl || '',
    apiKey: '',
    clearApiKey: false,
    itadApiKey: '',
    clearItadApiKey: false,
    revision: config.revision,
  })
}

async function load() {
  loading.value = true
  issue.value = ''
  notice.value = ''
  try {
    apply(await readAdminSteamConfig())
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
  testResult.value = null
  try {
    apply(await saveAdminSteamConfig({
      enabled: form.enabled,
      accountInput: form.accountInput.trim(),
      defaultRegion: form.defaultRegion,
      proxyUrl: form.proxyUrl.trim(),
      apiKey: form.apiKey.trim(),
      clearApiKey: form.clearApiKey,
      itadApiKey: form.itadApiKey.trim(),
      clearItadApiKey: form.clearItadApiKey,
      revision: form.revision,
    }))
    notice.value = '配置已保存并生效'
  } catch (error) {
    issue.value = error.message || '配置保存失败'
  } finally {
    busy.value = ''
  }
}

async function runTest() {
  if (!saved.value || changed.value || busy.value) return
  busy.value = 'test'
  issue.value = ''
  notice.value = ''
  testResult.value = null
  try {
    testResult.value = await testAdminSteamConnection()
  } catch (error) {
    issue.value = error.message || '连通性测试失败'
  } finally {
    busy.value = ''
  }
}

onMounted(load)
</script>

<template>
  <section class="steam-settings">
    <header class="heading">
      <div>
        <h1>Steam 配置管理</h1>
        <p>配置 Steam 账号信息、Web API Key、默认查价区服及可选代理。</p>
      </div>
      <div class="header-links">
        <RouterLink class="text-link" :to="{ name: 'admin-passcodes' }">口令管理 <ArrowUpRight :size="15" /></RouterLink>
        <RouterLink class="text-link" :to="{ name: 'steam' }">打开游戏库 <ArrowUpRight :size="15" /></RouterLink>
      </div>
    </header>

    <p v-if="loading" class="muted">正在读取配置…</p>
    <p v-if="issue" class="feedback error" role="alert">{{ issue }}</p>
    <ElButton v-if="!saved && !loading" @click="load">重新加载</ElButton>

    <form v-if="saved" class="settings-panel" @submit.prevent="save">
      <div class="panel-heading">
        <div class="panel-title"><Gamepad2 :size="20" /><h2>账号与默认区服</h2></div>
        <label class="switch-label">
          <ElSwitch v-model="form.enabled" :disabled="!!busy" aria-label="启用 Steam 账号数据" />
          {{ form.enabled ? '已启用账号数据' : '未启用账号数据' }}
        </label>
      </div>

      <fieldset :disabled="!!busy" class="fields">
        <label for="steam-account">
          SteamID64 / 自定义短链 / 个人主页链接
          <ElInput
            id="steam-account"
            v-model="form.accountInput"
            maxlength="255"
            placeholder="例如：76561198000000000 或 https://steamcommunity.com/id/yourname"
          />
          <span v-if="saved.steamId" class="hint-line">
            当前已解析 SteamID64：<code>{{ saved.steamId }}</code>
            <template v-if="saved.accountCachedAt"> · 最近缓存 {{ formatDateTimeShort(saved.accountCachedAt) }}</template>
          </span>
        </label>

        <fieldset class="region-choice">
          <legend>默认查价区服</legend>
          <label
            v-for="region in STEAM_REGIONS"
            :key="region.code"
            class="region-option"
            :class="{ selected: form.defaultRegion === region.code }"
          >
            <input v-model="form.defaultRegion" type="radio" name="steam-region" :value="region.code" />
            <span><strong>{{ region.label }}</strong><small>{{ region.code }} · {{ region.currency }}</small></span>
          </label>
        </fieldset>
      </fieldset>

      <div class="section-divider">
        <div class="panel-title"><KeyRound :size="19" /><h2>密钥配置（加密存储）</h2></div>
        <p v-if="!saved.encryptionReady" class="muted">
          尚未检测到可用的加密主密钥，请先在服务器配置 <code>BLOG_STEAM_CONFIG_MASTER_KEY</code>（或复用 <code>BLOG_AI_CONFIG_MASTER_KEY</code> / <code>BLOG_JWT_SECRET</code>）。
        </p>
        <p v-else class="muted">所有 Key 均以 AES-256-GCM 加密写入数据库，页面不回显明文。</p>

        <div class="key-block">
          <div class="key-status">
            <span>Steam Web API Key 来源</span>
            <strong>{{ keySources[saved.apiKeySource] }}</strong>
          </div>
          <label for="steam-api-key">
            <ElInput
              id="steam-api-key"
              v-model="form.apiKey"
              type="password"
              autocomplete="new-password"
              maxlength="512"
              placeholder="留空保留现有 Steam Web API Key"
              :disabled="!saved.encryptionReady || form.clearApiKey || !!busy"
            />
          </label>
          <label v-if="saved.apiKeySource === 'DATABASE'" class="checkbox-line">
            <input v-model="form.clearApiKey" type="checkbox" :disabled="!!busy" @change="form.apiKey = ''" />
            清除数据库中保存的 Steam Web API Key
          </label>
        </div>

        <div class="key-block">
          <div class="key-status">
            <span>IsThereAnyDeal API Key（可选，用于查史低）</span>
            <strong>{{ keySources[saved.itadKeySource] }}</strong>
          </div>
          <label for="steam-itad-key">
            <ElInput
              id="steam-itad-key"
              v-model="form.itadApiKey"
              type="password"
              autocomplete="new-password"
              maxlength="512"
              placeholder="可选，留空仍可查询 Steam 官方现价并记录本站观测最低价"
              :disabled="!saved.encryptionReady || form.clearItadApiKey || !!busy"
            />
          </label>
          <label v-if="saved.itadKeySource === 'DATABASE'" class="checkbox-line">
            <input v-model="form.clearItadApiKey" type="checkbox" :disabled="!!busy" @change="form.itadApiKey = ''" />
            清除数据库中保存的 ITAD API Key
          </label>
        </div>
      </div>

      <div class="section-divider">
        <div class="panel-title"><Globe :size="19" /><h2>网络增强（可选）</h2></div>
        <label for="steam-proxy" class="single-field">
          HTTP / HTTPS 代理地址
          <ElInput
            id="steam-proxy"
            v-model="form.proxyUrl"
            maxlength="500"
            placeholder="留空直连，例如：http://127.0.0.1:7890"
            :disabled="!!busy"
          />
          <span class="hint-line">若国内服务器访问 store.steampowered.com 偶发超时，可在此填入代理地址。</span>
        </label>
      </div>

      <div class="save-actions">
        <ElButton native-type="submit" type="primary" :loading="busy === 'save'" :disabled="!canSave || !changed || !!busy">
          保存配置
        </ElButton>
        <ElButton native-type="button" :disabled="!!busy" @click="load">重新读取</ElButton>
        <p v-if="notice" class="success" role="status">{{ notice }}</p>
        <p v-else-if="changed" class="muted">有尚未保存的修改</p>
      </div>
    </form>

    <section v-if="saved" class="settings-panel">
      <div class="connection-head">
        <div>
          <div class="panel-title"><PlugZap :size="20" /><h2>连通性测试</h2></div>
          <p class="muted">保存后分别检测商店查价、账号资料与可选 ITAD 史低接口。</p>
        </div>
        <ElButton :disabled="!!changed || !!busy" :loading="busy === 'test'" @click="runTest">
          测试连接
        </ElButton>
      </div>

      <ul v-if="testResult" class="test-list" role="status">
        <li :class="testResult.storeReachable ? 'ok' : 'fail'">
          <component :is="testResult.storeReachable ? CheckCircle2 : XCircle" :size="17" />
          <span><strong>Steam 商店查价</strong> · {{ testResult.storeMessage }}（{{ testResult.storeElapsedMs }} ms）</span>
        </li>
        <li :class="!testResult.accountChecked ? 'skip' : (testResult.accountReachable ? 'ok' : 'fail')">
          <component :is="!testResult.accountChecked ? PlugZap : (testResult.accountReachable ? CheckCircle2 : XCircle)" :size="17" />
          <span>
            <strong>Steam 账号接口</strong> · {{ testResult.accountMessage }}
            <template v-if="testResult.accountChecked">（{{ testResult.accountElapsedMs }} ms）</template>
          </span>
        </li>
        <li :class="!testResult.itadChecked ? 'skip' : (testResult.itadReachable ? 'ok' : 'fail')">
          <component :is="!testResult.itadChecked ? PlugZap : (testResult.itadReachable ? CheckCircle2 : XCircle)" :size="17" />
          <span><strong>ITAD 史低接口</strong> · {{ testResult.itadMessage }}</span>
        </li>
      </ul>
    </section>
  </section>
</template>

<style scoped>
.steam-settings { max-width: 840px; min-width: 0; }
.heading, .panel-heading, .panel-title, .key-status, .connection-head, .header-links { display: flex; align-items: center; gap: 12px; }
.heading { justify-content: space-between; flex-wrap: wrap; margin-bottom: 24px; }
.heading h1 { font-size: clamp(24px, 4vw, 32px); margin: 0 0 5px; }
.heading p, .muted { color: var(--color-muted); font-size: 13px; line-height: 1.55; }
.header-links { flex-wrap: wrap; gap: 14px; }
.settings-panel {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  padding: clamp(18px, 3.5vw, 28px);
  margin-bottom: 16px;
}
.panel-heading {
  justify-content: space-between;
  flex-wrap: wrap;
  border-bottom: 1px solid var(--color-border);
  padding-bottom: 16px;
  margin-bottom: 20px;
}
.panel-title svg { color: var(--color-accent); flex-shrink: 0; }
.panel-title h2 { font-size: 17px; margin: 0; }
.switch-label { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.fields, .region-choice { border: 0; padding: 0; margin: 0; min-width: 0; }
.fields { display: grid; gap: 18px; }
.fields > label, .single-field { display: grid; gap: 8px; font-size: 14px; font-weight: 650; }
.hint-line { font-weight: 400; font-size: 12px; color: var(--color-muted); overflow-wrap: anywhere; }
.region-choice { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.region-choice legend { font-size: 14px; font-weight: 650; margin-bottom: 8px; }
.region-option {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  cursor: pointer;
  transition: border-color 0.2s ease, background-color 0.2s ease;
}
.region-option.selected { background: var(--color-accent-soft); border-color: var(--color-accent); }
.region-option input, .checkbox-line input { accent-color: var(--color-accent); }
.region-option strong { display: block; font-size: 13.5px; }
.region-option small { display: block; font-size: 11px; color: var(--color-muted); font-family: var(--font-code); }
.section-divider {
  border-top: 1px solid var(--color-border);
  margin-top: 24px;
  padding-top: 20px;
  display: grid;
  gap: 14px;
}
.key-block { display: grid; gap: 8px; }
.key-status { flex-wrap: wrap; justify-content: space-between; font-size: 13px; color: var(--color-muted); }
.key-status strong { color: var(--color-accent); }
.checkbox-line { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--color-muted); }
.save-actions { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-top: 24px; }
.save-actions .el-button { margin: 0; }
.connection-head { justify-content: space-between; flex-wrap: wrap; gap: 12px; }
.connection-head .muted { margin-top: 6px; }
.test-list { list-style: none; padding: 14px 0 0; margin: 14px 0 0; border-top: 1px solid var(--color-border); display: grid; gap: 10px; font-size: 13px; }
.test-list li { display: flex; align-items: flex-start; gap: 8px; line-height: 1.5; }
.test-list li svg { flex-shrink: 0; margin-top: 2px; }
.test-list li.ok svg { color: var(--color-accent); }
.test-list li.fail { color: var(--el-color-danger); }
.test-list li.skip { color: var(--color-muted); }
.success { color: var(--color-accent); font-size: 13px; }
.feedback { border: 1px solid var(--color-border); border-radius: 8px; padding: 12px; margin-bottom: 16px; }
.error { color: var(--el-color-danger); }
@media (max-width: 600px) {
  .region-choice { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
