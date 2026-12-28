<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Cloud, CloudFog, CloudLightning, CloudRain, CloudSnow, CloudSun, MapPin, RefreshCw, Sun } from '@lucide/vue'
import { ElButton, ElDialog, ElInput, ElMessage, ElMessageBox, ElOption, ElSelect } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import { clearWeather, saveWeather } from './diaryApi.js'
import { describeCode, findCities, lookupWeather, preferredCity, presetCities, rememberCity } from './diaryWeather.js'

const props = defineProps({ date: String, today: String, day: Object, disabled: Boolean })
const queued = defineModel('queued')
const emit = defineEmits(['busy', 'saved'])
const stored = computed(() => props.day?.weather)
const place = ref(preferredCity())
const preview = ref(null)
const current = ref(null)
const editing = ref(false)
const writing = ref(false)
const fetching = ref(false)
const searching = ref(false)
const searchTerm = ref('')
const cities = ref([])
const cityOptions = computed(() => searchTerm.value.trim().length >= 2 ? cities.value : presetCities)
const issue = ref('')
const searchIssue = ref('')
const form = ref({})
const snapshot = computed(() => queued.value ?? stored.value ?? preview.value)
const action = computed(() => props.day ? '保存天气' : '随日记保存')
const condition = computed(() => {
  const code = snapshot.value?.weatherCode
  if (code === 0) return Sun
  if (code === 1 || code === 2) return CloudSun
  if (code === 45 || code === 48) return CloudFog
  if (code >= 95) return CloudLightning
  if ((code >= 71 && code <= 77) || code === 85 || code === 86) return CloudSnow
  return code >= 51 ? CloudRain : Cloud
})
let forecastRequest, cityRequest

function locationOf({ city, latitude, longitude }) {
  return { city, latitude, longitude }
}

async function query() {
  forecastRequest?.abort()
  const request = forecastRequest = new AbortController()
  fetching.value = true
  issue.value = ''
  current.value = null
  try {
    const result = await lookupWeather(place.value, props.date, props.today, request.signal)
    if (request.signal.aborted) return
    preview.value = result.snapshot
    current.value = result.current
    form.value = { ...result.snapshot }
  } catch (error) {
    if (request.signal.aborted) return
    issue.value = error instanceof RangeError ? '该日期超出查询范围，可手动填写。' : '天气暂不可用，可重试或手动填写。'
  } finally {
    if (!request.signal.aborted) fetching.value = false
  }
}

function reset() {
  forecastRequest?.abort()
  fetching.value = false
  issue.value = ''
  preview.value = current.value = null
  place.value = stored.value ? locationOf(stored.value) : preferredCity()
  if (!stored.value && !queued.value) query()
}
watch(() => stored.value?.version, reset, { immediate: true })
onBeforeUnmount(() => {
  forecastRequest?.abort()
  cityRequest?.abort()
})

function adjust() {
  searchIssue.value = ''
  searchTerm.value = ''
  cities.value = []
  form.value = { ...snapshot.value }
  editing.value = true
}

function close() {
  cityRequest?.abort()
  searching.value = false
  searchTerm.value = ''
  if (stored.value || queued.value) {
    forecastRequest?.abort()
    fetching.value = false
    current.value = null
    issue.value = ''
    preview.value = null
    place.value = locationOf(snapshot.value)
  }
}

async function search(term) {
  cityRequest?.abort()
  searchIssue.value = ''
  searchTerm.value = term
  cities.value = []
  searching.value = false
  if (term.trim().length < 2) return
  const request = cityRequest = new AbortController()
  searching.value = true
  try {
    const results = await findCities(term.trim(), request.signal)
    if (!request.signal.aborted) cities.value = results
  } catch {
    if (!request.signal.aborted) searchIssue.value = '城市搜索失败，请稍后重试。'
  } finally {
    if (!request.signal.aborted) searching.value = false
  }
}

function selectCity(city) {
  place.value = locationOf(city)
  rememberCity(place.value)
  searchTerm.value = ''
  form.value = {}
  preview.value = null
  query()
}

function chooseCity(id) {
  const city = cityOptions.value.find(item => item.latitude + ',' + item.longitude === id)
    || presetCities.find(item => item.latitude + ',' + item.longitude === id)
  if (!city) return
  selectCity(city)
}

function validTemperature(value) {
  return value != null && value !== '' && Number(value) >= -100 && Number(value) <= 70
}

async function persist(data) {
  if (props.disabled || writing.value) return
  if (!props.day) {
    queued.value = data
    editing.value = false
    return
  }
  writing.value = true
  emit('busy', true)
  try {
    const result = data
      ? await saveWeather(props.date, { ...data, version: stored.value?.version })
      : await clearWeather(props.date, stored.value.version)
    emit('saved', result)
    editing.value = false
    ElMessage.success(data ? '已保存当天的天气' : '已移除天气记录')
  } catch (error) {
    ElMessage.error({
      400: '请检查天气描述和气温范围。',
      401: '登录已失效，请重新登录。',
      403: '只有管理员可以保存天气。',
      404: '日记已不存在，请刷新页面。',
      409: '天气已在其他页面更新，请保留未保存的内容后刷新。',
    }[error.status] || '天气保存失败，请稍后重试。')
  } finally {
    writing.value = false
    emit('busy', false)
  }
}

function apply() {
  const { description, lowTemp, highTemp } = form.value
  if (!description?.trim() || !validTemperature(lowTemp) || !validTemperature(highTemp) || Number(lowTemp) > Number(highTemp)) {
    ElMessage.warning('请填写天气描述和气温，最低温不能高于最高温。')
    return
  }
  const original = preview.value ?? snapshot.value
  const data = { ...place.value, description: description.trim(), lowTemp: Number(lowTemp), highTemp: Number(highTemp) }
  const changed = !original || original.city !== data.city || original.description !== data.description
  data.weatherCode = changed ? null : original.weatherCode
  data.source = changed || original.lowTemp !== data.lowTemp || original.highTemp !== data.highTemp ? 'manual' : original.source
  persist(data)
}

async function remove() {
  if (queued.value) {
    queued.value = null
    editing.value = false
    reset()
    return
  }
  try {
    await ElMessageBox.confirm('只移除当天的天气记录，日记内容会保留。', '移除天气', {
      confirmButtonText: '确认移除', cancelButtonText: '取消', type: 'warning',
    })
  } catch { return }
  persist(null)
}
</script>

<template>
  <section class="weather" aria-label="当天天气">
    <div class="line">
      <button type="button" class="city" :disabled="disabled" @click="adjust">
        <MapPin :size="15" />{{ snapshot?.city || place.city }}
      </button>
      <div class="summary" aria-live="polite">
        <template v-if="snapshot">
          <component v-if="snapshot.weatherCode != null" :is="condition" :size="20" aria-hidden="true" />
          <strong>{{ snapshot.description }}</strong>
          <span>{{ snapshot.lowTemp }}° – {{ snapshot.highTemp }}°C</span>
        </template>
        <span v-else>{{ fetching ? '正在查询天气…' : issue }}</span>
      </div>
      <div class="controls">
        <ElButton v-if="!stored && !queued" text circle aria-label="重新查询天气" :disabled="fetching || disabled" @click="query">
          <RefreshCw :size="15" />
        </ElButton>
        <ElButton text :disabled="disabled" @click="adjust">{{ snapshot ? '调整' : '手动填写' }}</ElButton>
        <ElButton v-if="preview && !stored && !queued" text type="primary" :disabled="disabled || fetching" @click="persist(preview)">
          {{ action }}
        </ElButton>
      </div>
    </div>
    <div class="foot">
      <span v-if="issue && snapshot" role="alert">{{ issue }}</span>
      <span v-else-if="stored">已保存 · 阅读页可见</span>
      <span v-else-if="queued">将在保存第一条短记时记录</span>
      <span v-else-if="current">当前 {{ describeCode(current.weather_code) }} {{ current.temperature_2m }}°C · 湿度 {{ current.relative_humidity_2m }}% · 风速 {{ current.wind_speed_10m }} km/h</span>
      <span v-else-if="preview">{{ date < today ? '当日天气' : '当日预报' }} · 未保存</span>
      <a href="https://open-meteo.com/" target="_blank" rel="noreferrer">天气数据 Open-Meteo</a>
    </div>
    <ElDialog v-model="editing" title="调整天气" width="min(420px, calc(100vw - 32px))" append-to-body
      :close-on-click-modal="false" :show-close="!writing" :close-on-press-escape="!writing" @close="close">
      <form class="weather-form" @submit.prevent="apply">
        <div class="lookup">
          <ElSelect :model-value="place.city" aria-label="搜索城市" filterable remote :remote-method="search"
            :loading="searching" :disabled="writing" no-data-text="请输入至少两个字，或尝试拼音" @change="chooseCity">
            <ElOption v-for="city in cityOptions" :key="city.latitude + ',' + city.longitude" :value="city.latitude + ',' + city.longitude"
              :label="[city.city, city.region].filter(Boolean).join(' · ')" />
          </ElSelect>
          <ElButton :loading="fetching" :disabled="writing" @click="query">重新查询</ElButton>
        </div>
        <div class="preset-cities" role="group" aria-label="常用城市">
          <button v-for="city in presetCities" :key="city.city" type="button"
            class="city-chip" :aria-pressed="place.city === city.city" :disabled="writing"
            @click="selectCity(city)">{{ city.city }}</button>
        </div>
        <p v-if="issue || searchIssue" role="alert">{{ searchIssue || issue }}</p>
        <p v-else>{{ date }} · 阅读页将显示城市、天气描述和气温。</p>
        <label>天气描述
          <ElInput v-model="form.description" maxlength="32" placeholder="例如，午后有雨" :disabled="writing || fetching" />
        </label>
        <div class="temps">
          <label v-for="(label, key) in { lowTemp: '最低温', highTemp: '最高温' }" :key="key">{{ label }}（°C）
            <ElInput v-model="form[key]" type="number" min="-100" max="70" step="0.1" :disabled="writing || fetching" />
          </label>
        </div>
        <div class="buttons">
          <ElButton v-if="stored || queued" type="danger" text :disabled="writing" @click="remove">
            {{ stored ? '移除天气' : '取消记录' }}
          </ElButton>
          <ElButton :disabled="writing" @click="editing = false">取消</ElButton>
          <ElButton native-type="submit" type="primary" :loading="writing" :disabled="fetching">{{ action }}</ElButton>
        </div>
      </form>
    </ElDialog>
  </section>
</template>

<style scoped>
.weather {
  background: color-mix(in srgb, var(--color-accent-soft) 65%, var(--color-surface));
  border-radius: 9px; padding: 10px 14px 12px; min-width: 0;
}
.line, .city, .summary, .controls, .foot, .lookup, .buttons {
  display: flex; align-items: center; gap: 8px;
}
.line, .foot, .summary, .buttons { flex-wrap: wrap; }
.line { gap: 4px 16px; }
button.city {
  background: none; padding: 4px 0; border: 0; cursor: pointer; font-size: 14px;
  color: var(--color-accent); font-weight: 700; gap: 4px; overflow-wrap: anywhere;
}
.city:hover, .foot a:hover { text-decoration: underline; }
.summary { font-size: 14px; overflow-wrap: anywhere; }
.summary svg { color: var(--color-accent); }
.summary span { font-variant-numeric: tabular-nums; }
.controls { margin-left: auto; gap: 0; }
.controls :deep(.el-button) { margin: 0; padding: 5px 7px; font-size: 13px; }
.controls :deep(.el-button--primary) { color: var(--color-accent); font-weight: 700; }
.foot { margin-top: 3px; font-size: 12px; color: var(--color-muted); gap: 3px 10px; }
.foot a { margin-left: auto; }
.weather-form, .weather-form label, .temps { display: grid; gap: 14px; }
.weather-form label { gap: 5px; font-weight: 650; }
.temps { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.lookup :deep(.el-select) { min-width: 0; }
.preset-cities { display: flex; flex-wrap: wrap; gap: 6px; margin-top: -6px; }
.city-chip {
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: transparent;
  color: var(--color-muted);
  font-size: 12px;
  cursor: pointer;
  transition: color .15s ease, border-color .15s ease, background-color .15s ease;
}
.city-chip:hover:not(:disabled) { color: var(--color-accent); border-color: var(--color-accent); }
.city-chip[aria-pressed='true'] {
  color: var(--color-accent);
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  font-weight: 700;
}
.city-chip:disabled { opacity: .6; cursor: not-allowed; }
.weather-form p { color: var(--color-muted); font-size: 13px; }
.weather-form [role="alert"] { color: var(--el-color-danger); }
.buttons { justify-content: flex-end; margin-top: 6px; gap: 6px; }
.buttons :deep(.el-button) { margin: 0; padding-inline: 10px; }
.buttons :deep(.el-button--danger) { margin-right: auto; padding-inline: 0; }
.buttons :deep(.el-button--primary) { --el-button-text-color: var(--color-on-accent); }
@media (max-width: 560px) {
  .weather { padding: 9px 10px; }
  .line { gap: 3px 10px; }
  .controls { width: 100%; justify-content: flex-end; }
  .foot { border-top: 1px solid var(--color-border); padding-top: 6px; }
}
</style>
