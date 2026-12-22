<script setup>
import { computed, onUnmounted, ref, watch } from 'vue'
import { ArrowLeft, ChevronDown, ChevronLeft, ChevronRight, CloudOff, CloudSun, Feather, List, LockKeyhole, Moon, NotebookPen, Sun, TreePine } from '@lucide/vue'
import { RouterLink, useRoute } from 'vue-router'
import { appearance } from '../../composables/useAppearance'
import DiaryEntry from './DiaryEntry.vue'
import DiaryWeatherEffect from './DiaryWeatherEffect.vue'
import { listPublished, readPublished, unlockDiary } from './diaryApi.js'
import { diaryMonths, readingEntry } from './diaryReader.js'

const route = useRoute()
const cover = `${import.meta.env.BASE_URL}images/diary-cover.webp`
const entries = ref([])
const months = computed(() => diaryMonths(entries.value))
const index = computed(() => entries.value.findIndex(entry => entry.date === route.query.date))
const position = computed(() => Math.max(0, index.value))
const current = computed(() => entries.value[position.value])
const detail = ref(null)
const loading = ref(true)
const listError = ref(false)
const readError = ref('')
const locked = ref(false)
const passcode = ref('')
const unlocking = ref(false)
const unlockError = ref('')
const reload = ref(0)
const open = ref(false)
const night = ref(appearance.colorMode === 'dark')
const landscape = ref(null)
const sheet = ref(null)
const ready = ref(false)
const motion = window.matchMedia('(prefers-reduced-motion: reduce)')
const reduced = ref(motion.matches)
const syncMotion = () => { reduced.value = motion.matches }
motion.addEventListener('change', syncMotion)
onUnmounted(() => motion.removeEventListener('change', syncMotion))

const weatherKey = 'blog.diary.weatherEffects'
const effectsOn = ref(true)
try { effectsOn.value = localStorage.getItem(weatherKey) !== 'off' } catch {}
function toggleWeather() {
  effectsOn.value = !effectsOn.value
  try { localStorage.setItem(weatherKey, effectsOn.value ? 'on' : 'off') } catch {}
}

// Wait for this page's artwork without delaying the text or reviving a previous date.
watch(detail, async (entry, _, onCleanup) => {
  ready.value = false
  if (!entry?.weatherEffect) return
  let cancelled = false
  onCleanup(() => { cancelled = true })
  const images = [landscape.value, ...sheet.value.querySelectorAll('article img')]
  await Promise.allSettled(images.map(image => image.decode()))
  if (!cancelled) ready.value = true
}, { flush: 'post' })
const pageLink = entry => ({ name: 'diary', query: { date: entry.date } })
const number = n => String(n).padStart(2, '0')

function lockDiary() {
  locked.value = true
  entries.value = []
  detail.value = null
  open.value = false
}

async function unlock() {
  if (unlocking.value || !passcode.value.trim()) return
  unlocking.value = true
  unlockError.value = ''
  try {
    await unlockDiary(passcode.value)
    passcode.value = ''
    locked.value = false
    reload.value++
  } catch (error) {
    unlockError.value = error.status === 401 ? '口令不正确，请重新输入。'
      : error.status === 429 ? '尝试次数过多，请稍后再试。' : '验证失败，请稍后重试。'
  } finally {
    unlocking.value = false
  }
}

watch(() => route.query.date, () => { open.value = false })

watch(reload, async (_, __, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  listError.value = false
  try {
    const rows = await listPublished(controller.signal)
    if (!controller.signal.aborted) {
      locked.value = false
      entries.value = rows
    }
  } catch (error) {
    if (!controller.signal.aborted) {
      entries.value = []
      if (error.status === 401) lockDiary()
      else listError.value = true
    }
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

watch([current, loading], async ([entry, pending], _, onCleanup) => {
  detail.value = null
  readError.value = ''
  if (pending || !entry) return
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  try {
    const row = await readPublished(entry.date, controller.signal)
    if (!controller.signal.aborted) detail.value = readingEntry(row)
  } catch (error) {
    if (!controller.signal.aborted) {
      if (error.status === 401) lockDiary()
      else readError.value = error.status === 404 ? '这篇日记已不再公开。' : '日记正文加载失败。'
    }
  }
}, { immediate: true })
</script>

<template>
  <main class="diary" :class="{ night }" @keydown.esc="open = false">
    <header class="cover">
      <img ref="landscape" class="landscape" :src="cover" alt="" fetchpriority="high" />
      <div class="toolbar">
        <RouterLink :to="{ name: 'hub' }"><ArrowLeft :size="18" />站点导航</RouterLink>
        <RouterLink class="write" :to="{ name: 'admin-diary' }"><NotebookPen :size="17" />写日记</RouterLink>
        <button v-if="detail?.weatherEffect && !reduced" type="button" aria-label="天气特效"
          :aria-pressed="effectsOn" :title="effectsOn ? '关闭天气特效' : '开启天气特效'" @click="toggleWeather">
          <CloudSun v-if="effectsOn" :size="19" /><CloudOff v-else :size="19" />
        </button>
        <button type="button" :aria-label="night ? '日间阅读' : '夜间阅读'" @click="night = !night">
          <Sun v-if="night" :size="19" /><Moon v-else :size="19" />
        </button>
      </div>
      <div class="cover-title">
        <h1>林间手记</h1>
        <button
          v-if="entries.length"
          type="button"
          class="toggle"
          aria-controls="diary-index"
          :aria-expanded="open"
          @click="open = !open"
        >
          <List :size="16" />目录<ChevronDown :size="15" />
        </button>
      </div>
      <nav v-if="entries.length" id="diary-index" :class="{ open }" aria-label="日记目录">
        <section v-for="[month, records] in months" :key="month">
          <h2><time :datetime="month">{{ month.slice(0, 4) }} 年 {{ Number(month.slice(5)) }} 月</time></h2>
          <RouterLink
            v-for="entry in records"
            :key="entry.date"
            :to="pageLink(entry)"
            :aria-current="entry === current ? 'page' : 'false'"
            @click="open = false"
          >
            <time :datetime="entry.date">{{ entry.date.slice(-2) }}</time>
            {{ entry.title || '当日手记' }}
            <Feather v-if="entry === current" :size="17" aria-hidden="true" />
          </RouterLink>
        </section>
      </nav>
    </header>

    <div class="paper">
      <div ref="sheet" class="sheet">
        <span class="ribbon" aria-hidden="true"><TreePine :size="22" :stroke-width="1.5" /></span>
        <section v-if="locked" class="unlock-panel" aria-labelledby="unlock-title">
          <span class="lock-icon"><LockKeyhole :size="26" :stroke-width="1.5" /></span>
          <h2 id="unlock-title">林间手记 · 私人阅读</h2>
          <p>请输入阅读口令。验证成功后，此浏览器可在授权有效期内阅读。</p>
          <form @submit.prevent="unlock">
            <label for="diary-passcode">阅读口令</label>
            <input id="diary-passcode" v-model="passcode" type="password" maxlength="72"
              autocomplete="off" required placeholder="输入口令" />
            <p v-if="unlockError" class="unlock-error" role="alert">{{ unlockError }}</p>
            <button type="submit" :disabled="unlocking || !passcode.trim()">{{ unlocking ? '正在验证…' : '翻开手记' }}</button>
          </form>
        </section>
        <p v-else-if="loading" class="notice" role="status">正在翻开手记…</p>
        <p v-else-if="listError" class="notice" role="alert">暂时无法加载日记。<button @click="reload++">重试</button></p>
        <template v-else-if="current">
          <p v-if="route.query.date && index < 0" class="notice" role="status">这一天没有日记，已为你翻到最新一篇。</p>
          <p v-if="readError" class="notice" role="alert">{{ readError }}<button @click="reload++">重试</button></p>
          <DiaryEntry v-else-if="detail" :key="detail.date" :entry="detail" />
          <p v-else class="notice" role="status">正在加载正文…</p>
          <nav class="pager" aria-label="翻页">
            <RouterLink v-if="position > 0" :to="pageLink(entries[position - 1])" aria-current="false" rel="prev">
              <ChevronLeft :size="17" />上一篇
            </RouterLink>
            <span v-else aria-disabled="true"><ChevronLeft :size="17" />上一篇</span>
            <span class="counter" aria-live="polite" aria-atomic="true">
              <b>{{ number(position + 1) }}</b> / {{ number(entries.length) }}
            </span>
            <RouterLink v-if="position + 1 < entries.length" :to="pageLink(entries[position + 1])" aria-current="false" rel="next">
              下一篇<ChevronRight :size="17" />
            </RouterLink>
            <span v-else aria-disabled="true">下一篇<ChevronRight :size="17" /></span>
          </nav>
        </template>
        <p v-else class="notice">还没有公开的日记。</p>
      </div>
    </div>
    <DiaryWeatherEffect v-if="ready && detail?.weatherEffect && effectsOn && !reduced"
      :key="detail.date" :kind="detail.weatherEffect" :cover="landscape" :night="night" />
  </main>
</template>

<style scoped>
.diary {
  --script: 'STKaiti', 'KaiTi', 'Kaiti SC', var(--font-ui-serif);
  --page: #faf6eb;
  --ink: #263e36;
  --subtle: #666c5e;
  --rule: rgb(106 108 79 / 19%);
  --rust: #99472b;
  display: grid;
  grid-template-columns: clamp(340px, 37vw, 700px) minmax(0, 1fr);
  min-height: 100dvh;
  color: var(--ink);
  background: var(--page);
  font-family: var(--font-ui-sans);
}
.night {
  --page: #202c2a;
  --ink: #eee9d8;
  --subtle: #c1c1ac;
  --rule: rgb(225 222 192 / 16%);
  --rust: #f3a379;
}
.night .landscape { filter: brightness(.68); }
.diary :focus-visible { outline-color: currentColor; outline-offset: 2px; }
.cover {
  position: sticky;
  top: 0;
  height: 100dvh;
  isolation: isolate;
  display: flex;
  flex-direction: column;
  justify-content: end;
  padding: 0 clamp(32px, 4vw, 78px) clamp(28px, 5vh, 62px);
  color: #fff8e6;
  background: #102e29;
}
.landscape, .cover::before {
  position: absolute;
  inset: 0;
  height: 100%;
  z-index: -2;
  object-fit: cover;
  object-position: 60% 38%;
}
.cover::before {
  content: '';
  z-index: -1;
  background: linear-gradient(#081f20a6, transparent 17%, transparent 36%, #092421b8 58%, #08252099);
}
.toolbar, .cover-title { display: flex; justify-content: space-between; align-items: center; }
.toolbar { position: absolute; inset: 20px 6% auto; }
.toolbar .write { margin-left: auto; margin-right: 18px; }
.notice button { border: 0; background: transparent; text-decoration: underline; cursor: pointer; }
.cover button, .toolbar a {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  min-height: 42px;
  border: 0;
  padding: 0;
  background: transparent;
  font-size: 14px;
  cursor: pointer;
  text-shadow: 0 1px 4px #102e29;
}
.toolbar button { width: 42px; border-radius: 50%; background: #0a282859; }
.toolbar button + button { margin-left: 6px; }
.toolbar button[aria-pressed="false"] { color: #efe7d5; }
.toolbar button:hover, .cover .toggle:hover { background: #0a2828ab; }
.toolbar a:hover, .pager a:hover { text-decoration: underline; text-underline-offset: 5px; }
.cover-title h1 {
  font: 500 clamp(40px, 3.8vw, 60px)/1.25 var(--script);
  letter-spacing: .12em;
  text-shadow: 0 2px 10px #0b302d;
}
.cover .toggle { display: none; }
#diary-index {
  max-height: 42dvh;
  margin: 22px -12px 0;
  padding-inline: 12px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: #f8ebcd66 transparent;
}
#diary-index section + section { margin-top: 18px; }
#diary-index h2 {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 7px;
  font: 400 13px/1.6 var(--font-ui);
  letter-spacing: .1em;
  color: #f3dfb8;
}
#diary-index h2::after { content: ''; height: 1px; flex: 1; background: #ebdfba52; }
#diary-index a {
  overflow-wrap: anywhere;
  display: flex;
  align-items: center;
  gap: 22px;
  min-height: 40px;
  margin-inline: -6px;
  padding-inline: 6px;
  font-size: 16px;
  letter-spacing: .07em;
  border-radius: 4px;
}
#diary-index a time { font: 17px 'Times New Roman', serif; }
#diary-index a:hover { background: #fff8e618; }
#diary-index [aria-current="page"] { color: #ffce83; }
#diary-index svg { margin-left: auto; }

.paper {
  display: flex;
  padding-inline: clamp(44px, 6vw, 124px);
  background-image: linear-gradient(90deg, #44290c21, #53361708 14px, transparent 44px),
                    radial-gradient(ellipse at center, transparent 50%, #b0864110);
}
.sheet {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  max-width: 700px;
  margin-inline: auto;
  padding-block: clamp(48px, 7vh, 88px) clamp(28px, 4vh, 54px);
}
.ribbon {
  position: absolute;
  top: 0;
  right: 2%;
  display: grid;
  place-items: center;
  width: 40px;
  height: clamp(70px, 10vh, 105px);
  padding-top: 12px;
  color: #ffe2b4;
  background: linear-gradient(90deg, #963e29, #b95637 16%, #a4442b 88%, #8d3928);
  clip-path: polygon(0 0,100% 0,100% 100%,50% 86%,0 100%);
}
.notice { margin: 45px 0 24px; color: var(--rust); }
.unlock-panel { width: min(100%, 390px); margin: auto; padding: 36px 4px 56px; }
.lock-icon { display: grid; place-items: center; width: 52px; height: 52px; color: var(--rust); border: 1px solid var(--rule); border-radius: 50%; }
.unlock-panel h2 { margin-block: 18px 8px; font: 700 clamp(25px, 3vw, 37px)/1.35 var(--script); }
.unlock-panel > p { color: var(--subtle); font-size: 14px; line-height: 1.7; }
.unlock-panel form { display: grid; gap: 12px; margin-top: 28px; }
.unlock-panel label { font-size: 14px; font-weight: 600; }
.unlock-panel input { min-width: 0; border: 1px solid var(--subtle); border-radius: 5px; padding: 12px; background: transparent; font-size: 16px; }
.unlock-panel button { background: var(--ink); color: var(--page); border: 0; border-radius: 5px; min-height: 46px; cursor: pointer; }
.unlock-panel button:disabled { opacity: .5; cursor: default; }
.unlock-error { color: var(--rust); font-size: 14px; }
.pager {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  margin-top: auto;
  padding-top: 18px;
  border-top: 1px solid var(--rule);
  font-size: 14px;
}
.pager > * { display: inline-flex; align-items: center; gap: 7px; justify-self: start; min-height: 42px; }
.pager > :last-child { justify-self: end; }
.pager [aria-disabled] { opacity: .42; }
.counter { font: 16px 'Times New Roman', serif; color: var(--subtle); }
.counter b { font-weight: 400; color: var(--rust); }
@media (min-width: 821px) and (max-height: 820px) {
  .sheet { padding-block: 34px 14px; }
  .pager { padding-top: 10px; }
}
@media (max-width: 820px) {
  .diary { display: flex; flex-direction: column; }
  .cover { position: relative; height: auto; padding: 0 6% 18px; }
  .cover::before { background: linear-gradient(#061f218c, transparent 38%, #0a2927b8); }
  .landscape, .cover::before { height: clamp(190px, 45vw, 260px); }
  .landscape { object-position: 58% 32%; }
  .toolbar { inset-block-start: 8px; }
  .cover-title { height: clamp(172px, 45vw - 18px, 242px); align-items: end; }
  .cover-title h1 { font-size: clamp(32px, 8.7vw, 44px); }
  .cover .toggle { display: inline-flex; border: 1px solid #fff9; border-radius: 5px; padding-inline: 10px; background: #0a282873; }
  .toggle[aria-expanded="true"] svg:last-child { transform: rotate(180deg); }
  #diary-index { display: none; max-height: none; }
  #diary-index.open { display: block; }
  .paper { flex: 1; padding-inline: 6%; background: none; }
  .sheet { padding-block: 30px 18px; }
  .ribbon { width: 30px; height: 60px; }
  .pager { padding-top: 10px; }
}
</style>
