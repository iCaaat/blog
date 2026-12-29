<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
  ArrowRight,
  Bookmark,
  Compass,
  FileText,
  Folder,
  LayoutGrid,
  Leaf,
  Lock,
  PenLine,
  RotateCw,
  Sparkles,
  Sun,
} from '@lucide/vue'
import { RouterLink, useRouter } from 'vue-router'
import ValleyLandscapeArt from './components/ValleyLandscapeArt.vue'
import NotebookStillLifeArt from './components/NotebookStillLifeArt.vue'
import { appearance } from '../../composables/useAppearance'
import { SITE_BRAND_NAME } from '../../config/appearance'
import { handleSpotlightMove } from '../../composables/useSpotlight'
import { fetchPosts, fetchPostStats } from '../../api/posts.js'
import { fetchResources } from '../resources/resourcesApi.js'

const router = useRouter()
const livePosts = ref([])
const postsLoading = ref(true)
const postsError = ref('')
const postStats = ref(null) // { total, thisYear }
const resourceCount = ref(null)
let activeController = null

// Live digital clock
const now = ref(new Date())
let clockTimer = 0

// Hidden 4-click admin entry on the top-left clock (redirect only, no auto-login)
const ADMIN_TAP_TARGET = 4
const ADMIN_TAP_WINDOW_MS = 1200
let adminTapCount = 0
let adminTapResetTimer = 0

function handleClockTap() {
  window.clearTimeout(adminTapResetTimer)
  adminTapCount += 1
  if (adminTapCount >= ADMIN_TAP_TARGET) {
    adminTapCount = 0
    adminTapResetTimer = 0
    router.push({ name: 'admin-posts' })
    return
  }
  adminTapResetTimer = window.setTimeout(() => {
    adminTapCount = 0
    adminTapResetTimer = 0
  }, ADMIN_TAP_WINDOW_MS)
}

const timeText = computed(() => {
  const h = String(now.value.getHours()).padStart(2, '0')
  const m = String(now.value.getMinutes()).padStart(2, '0')
  return `${h}:${m}`
})

const monthNum = computed(() => String(now.value.getMonth() + 1).padStart(2, '0'))
const dayNum = computed(() => String(now.value.getDate()).padStart(2, '0'))
const weekdayText = computed(() => ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][now.value.getDay()])
const seasonName = computed(() => {
  const m = now.value.getMonth() + 1
  if (m >= 3 && m <= 5) return '春'
  if (m >= 6 && m <= 8) return '夏'
  if (m >= 9 && m <= 11) return '秋'
  return '冬'
})

const currentTheme = computed(() => appearance.theme)

// Theme-specific curated daily quotes & ambience signatures
const themeQuoteLibraries = {
  paper: [
    { line1: '把日子过成想要的样子，', line2: '慢慢来，也很好。', mood: '平静专注', progress: 62 },
    { line1: '在喧嚣之外留一处微光，', line2: '写字、思考、听风。', mood: '舒展从容', progress: 74 },
    { line1: '不必追赶每一阵季风，', line2: '扎根的地方自有山海。', mood: '沉静笃定', progress: 68 },
  ],
  christmas: [
    { line1: '炉火正温，雪落山间，', line2: '愿冬夜漫长且安宁。', mood: '暖冬微醺', progress: 78 },
    { line1: '把这一年的光亮收进窗内，', line2: '静候新岁的第一缕晨风。', mood: '岁末静思', progress: 84 },
    { line1: '松针落霜，星河悬窗，', line2: '宜泡热茶，读旧信新篇。', mood: '松林冬夜', progress: 70 },
  ],
  manual: [
    { line1: '保持好奇与克制，', line2: '用代码构筑清晰的秩序。', mood: 'FLOW · 专注', progress: 82 },
    { line1: '把复杂拆解为优雅的结构，', line2: '让工具安静地服务于思考。', mood: 'SYS · 构建中', progress: 66 },
    { line1: '每一次抽象与重构，', line2: '都是在为未来留出余地。', mood: 'ORBIT · 在线', progress: 74 },
  ],
  magazine: [
    { line1: '在慢下来的午后光影里，', line2: '与一本好书和一段旋律相遇。', mood: '静读时光', progress: 64 },
    { line1: '记录并非为了对抗遗忘，', line2: '而是给寻常时刻加一道暖框。', mood: '胶片漫步', progress: 76 },
    { line1: '风过拱廊，落日沉海，', line2: '最好的篇章常常写于闲暇。', mood: '落日画报', progress: 70 },
  ],
}

const themeSignatures = {
  paper: {
    subtitle: '这里是我的数字花园，收纳文章、思考与日常的微光。',
    caption: `山海 · 落日 · ${SITE_BRAND_NAME}`,
    quoteLabel: '今日一句 / 状态',
  },
  christmas: {
    subtitle: '雪落林梢，灯暖轩窗，在这里收纳这一年的记录与微光。',
    caption: `冬夜 · 雪松 · ${SITE_BRAND_NAME}`,
    quoteLabel: '冬夜短笺 / 状态',
  },
  manual: {
    subtitle: '个人数字工作台，沉淀工程笔记、系统思考与效率工具。',
    caption: `星轨 · 矩阵 · ${SITE_BRAND_NAME}`,
    quoteLabel: 'LOG / 运行状态',
  },
  magazine: {
    subtitle: '一本持续更新的个人季刊，珍藏阅读随笔与生活切面。',
    caption: `落日 · 拱廊 · ${SITE_BRAND_NAME}`,
    quoteLabel: '卷首语 / 刊记',
  },
}

const activeThemeMeta = computed(() => themeSignatures[currentTheme.value] ?? themeSignatures.paper)
const quoteIdx = ref(0)
const currentQuote = computed(() => {
  const list = themeQuoteLibraries[currentTheme.value] ?? themeQuoteLibraries.paper
  return list[quoteIdx.value % list.length]
})
function cycleQuote() {
  quoteIdx.value += 1
}

function shortMonthDay(raw) {
  if (!raw) return '近期'
  return raw.slice(5, 10)
}

const displayRecent = computed(() => {
  const thumbs = ['valley', 'aurora', 'desk']
  return livePosts.value.slice(0, 3).map((post, idx) => ({
    slug: post.slug,
    title: post.title,
    category: post.category || '文章',
    dateLabel: shortMonthDay(post.publishedAt ?? post.date),
    readMinutes: post.readingMinutes ?? 1,
    coverUrl: post.coverUrl || '',
    coverAlt: post.coverAlt || '',
    thumbKind: thumbs[idx % thumbs.length],
    excerpt: post.excerpt || '',
  }))
})

const featuredArticle = computed(() => displayRecent.value[0] ?? null)

function tagToneClass(category = '') {
  if (category.includes('技') || category.includes('码') || category.includes('AI')) return 'tag--tech'
  if (category.includes('生') || category.includes('日')) return 'tag--life'
  return 'tag--essay'
}

async function loadHomeData() {
  activeController?.abort()
  const controller = new AbortController()
  activeController = controller

  postsLoading.value = true
  postsError.value = ''

  const [postsRes, statsRes, resourcesRes] = await Promise.allSettled([
    fetchPosts({ size: 3, signal: controller.signal }),
    fetchPostStats(controller.signal),
    fetchResources(controller.signal),
  ])

  if (controller.signal.aborted) return

  if (postsRes.status === 'fulfilled' && postsRes.value) {
    livePosts.value = postsRes.value.records ?? []
    if (statsRes.status !== 'fulfilled') {
      postStats.value = { total: postsRes.value.total ?? livePosts.value.length, thisYear: null }
    }
  } else {
    livePosts.value = []
    postsError.value = postsRes.reason?.message || '文章加载失败'
  }

  if (statsRes.status === 'fulfilled' && statsRes.value) {
    postStats.value = statsRes.value
  }

  if (resourcesRes.status === 'fulfilled' && Array.isArray(resourcesRes.value)) {
    resourceCount.value = resourcesRes.value.length
  }

  postsLoading.value = false
}

onMounted(() => {
  clockTimer = window.setInterval(() => {
    now.value = new Date()
  }, 15000)
  loadHomeData()
})

onBeforeUnmount(() => {
  activeController?.abort()
  window.clearInterval(clockTimer)
  window.clearTimeout(adminTapResetTimer)
})
</script>

<template>
  <div class="aurora-home" :class="`home-theme--${currentTheme}`" @pointermove="handleSpotlightMove">
    <!-- ======================== ROW 1: HERO STAGE (7 cols) + RECENT & QUOTE STACK (5 cols) ======================== -->
    <div class="bento-row-top">
      <!-- 1A. Left Hero Theme Landscape Card -->
      <section class="aurora-card hero-valley-card" aria-label="栖光主画卷">
        <div class="hero-art-bg">
          <ValleyLandscapeArt :theme="currentTheme" />
        </div>

        <!-- Top Live Clock & Date Badge -->
        <div class="hero-top-row">
          <div class="hero-clock-block" @click="handleClockTap">
            <div class="clock-line">
              <i class="emerald-dot" aria-hidden="true" />
              <time class="hero-clock-digits">{{ timeText }}</time>
            </div>
            <div class="clock-sub">
              <span>{{ monthNum }} · {{ dayNum }} {{ weekdayText }}</span>
              <Sparkles :size="11" aria-hidden="true" />
            </div>
          </div>

          <span class="hero-glass-chip">
            <Sparkles :size="12" aria-hidden="true" />
            <span>{{ monthNum }} · {{ dayNum }} · {{ weekdayText }}</span>
          </span>
        </div>

        <!-- Main Copy & Dual Action Pills -->
        <div class="hero-center-copy">
          <h1 class="hero-headline">
            <span>在{{ SITE_BRAND_NAME }}里，</span>
            <br />
            <span>慢慢记录生活<em class="gold-period">。</em></span>
          </h1>
          <p class="hero-subtitle">{{ activeThemeMeta.subtitle }}</p>

          <div class="hero-btn-group">
            <RouterLink class="mint-solid-btn" :to="{ name: 'posts' }">
              <span>文章</span>
              <ArrowRight :size="15" aria-hidden="true" />
            </RouterLink>
            <RouterLink class="frosted-ghost-btn" :to="{ name: 'hub' }">
              <Compass :size="15" aria-hidden="true" />
              <span>导航</span>
            </RouterLink>
          </div>
        </div>

        <!-- Bottom Live Stats Pill & Scene Signature -->
        <div class="hero-bottom-row">
          <div class="hero-stat-pill">
            <Leaf :size="12" class="stat-leaf" aria-hidden="true" />
            <span v-if="postStats !== null">
              已记录 <strong>{{ postStats.total }}</strong> 篇
              <template v-if="postStats.thisYear !== null"> · 今年新增 <strong>{{ postStats.thisYear }}</strong> 篇</template>
            </span>
            <span v-else-if="postsLoading">同步文章记录中…</span>
            <span v-else>文章 · 日记 · 随想归档</span>
          </div>

          <span class="hero-caption">{{ activeThemeMeta.caption }}</span>
        </div>
      </section>

      <!-- 1B. Right Column Stack: Recent List Card + Daily Quote/Status Card -->
      <div class="right-side-stack">
        <!-- Recent Published Articles Card -->
        <section class="aurora-card recent-list-card" aria-label="近期文章">
          <header class="card-bar">
            <span class="bar-title">
              <i class="emerald-dot" aria-hidden="true" />
              <span>近期</span>
            </span>
            <RouterLink class="bar-more-link" :to="{ name: 'posts' }">
              <Sparkles :size="11" aria-hidden="true" />
              <span>查看全部</span>
              <ArrowRight :size="13" aria-hidden="true" />
            </RouterLink>
          </header>

          <!-- Loading Skeleton -->
          <div v-if="postsLoading" class="recent-skeletons" aria-hidden="true">
            <div v-for="n in 3" :key="n" class="recent-skeleton-row" />
          </div>

          <!-- Error Retry State -->
          <div v-else-if="postsError" class="recent-fallback-box">
            <p>{{ postsError }}</p>
            <button type="button" class="mini-retry-btn" @click="loadHomeData">
              <RotateCw :size="12" aria-hidden="true" />
              <span>重试</span>
            </button>
          </div>

          <!-- Empty Published State -->
          <div v-else-if="!displayRecent.length" class="recent-fallback-box">
            <FileText :size="18" class="empty-icon" aria-hidden="true" />
            <p>暂无已发布文章</p>
          </div>

          <!-- Live Published Posts -->
          <ul v-else class="recent-rows">
            <li v-for="item in displayRecent" :key="item.slug" class="recent-row-item">
              <RouterLink class="recent-row-link" :to="{ name: 'post', params: { slug: item.slug } }">
                <span class="recent-thumb" aria-hidden="true">
                  <img v-if="item.coverUrl" :src="item.coverUrl" :alt="item.coverAlt" loading="lazy" />
                  <svg v-else-if="item.thumbKind === 'valley'" viewBox="0 0 88 54" preserveAspectRatio="xMidYMid slice">
                    <defs>
                      <linearGradient id="th-v" x1="0" y1="0" x2="1" y2="1">
                        <stop offset="0%" stop-color="#133a35" />
                        <stop offset="60%" stop-color="#647c62" />
                        <stop offset="100%" stop-color="#f2ba6d" />
                      </linearGradient>
                    </defs>
                    <rect width="88" height="54" fill="url(#th-v)" />
                    <circle cx="58" cy="22" r="8" fill="#ffeaa8" />
                    <path d="M 0 40 L 22 25 L 44 35 L 68 23 L 88 31 L 88 54 L 0 54 Z" fill="#1b4840" />
                    <path d="M 0 46 L 30 34 L 58 42 L 88 35 L 88 54 L 0 54 Z" fill="#0d2823" />
                  </svg>
                  <svg v-else-if="item.thumbKind === 'aurora'" viewBox="0 0 88 54" preserveAspectRatio="xMidYMid slice">
                    <defs>
                      <linearGradient id="th-a" x1="0" y1="0" x2="1" y2="1">
                        <stop offset="0%" stop-color="#0d2838" />
                        <stop offset="55%" stop-color="#1e5c64" />
                        <stop offset="100%" stop-color="#7be0c3" />
                      </linearGradient>
                    </defs>
                    <rect width="88" height="54" fill="url(#th-a)" />
                    <ellipse cx="52" cy="24" rx="26" ry="10" fill="#a8f5dc" opacity="0.45" />
                    <line x1="20" y1="36" x2="68" y2="36" stroke="#d8fff2" stroke-width="1.5" opacity="0.6" />
                    <rect y="38" width="88" height="16" fill="#0b222c" opacity="0.65" />
                  </svg>
                  <svg v-else viewBox="0 0 88 54" preserveAspectRatio="xMidYMid slice">
                    <defs>
                      <linearGradient id="th-d" x1="0" y1="0" x2="1" y2="1">
                        <stop offset="0%" stop-color="#8c5438" />
                        <stop offset="55%" stop-color="#c98856" />
                        <stop offset="100%" stop-color="#ead0ab" />
                      </linearGradient>
                    </defs>
                    <rect width="88" height="54" fill="url(#th-d)" />
                    <circle cx="24" cy="28" r="18" fill="#d98754" opacity="0.6" />
                    <polygon points="36,34 62,24 84,34 58,46" fill="#f7efe2" />
                    <line x1="45" y1="33" x2="66" y2="28" stroke="#c5b49b" stroke-width="1.4" />
                    <line x1="50" y1="37" x2="71" y2="32" stroke="#c5b49b" stroke-width="1.4" />
                  </svg>
                </span>

                <div class="recent-info">
                  <h3 class="recent-item-title">{{ item.title }}</h3>
                  <span class="recent-item-meta">{{ item.dateLabel }} · {{ item.readMinutes }} 分钟</span>
                </div>

                <span class="category-chip" :class="tagToneClass(item.category)">
                  {{ item.category }}
                </span>
              </RouterLink>
            </li>
          </ul>
        </section>

        <!-- Daily Quote / Status Theme-Aware Emblem Card -->
        <section class="aurora-card daily-quote-card" aria-label="今日一句与状态" @click="cycleQuote">
          <svg v-if="currentTheme === 'manual'" class="quote-foliage-art" viewBox="0 0 180 140" aria-hidden="true">
            <g stroke="#68c6ff" fill="none" opacity="0.26">
              <circle cx="132" cy="86" r="46" stroke-dasharray="4 5" stroke-width="1.2" />
              <circle cx="132" cy="86" r="28" stroke-width="1.2" />
              <ellipse cx="132" cy="86" rx="54" ry="18" transform="rotate(-22 132 86)" stroke-width="1.2" />
              <line x1="84" y1="86" x2="176" y2="86" stroke-width="0.9" opacity="0.6" />
              <line x1="132" y1="36" x2="132" y2="134" stroke-width="0.9" opacity="0.6" />
              <circle cx="132" cy="86" r="5" fill="#7be8ff" stroke="none" />
            </g>
          </svg>
          <svg v-else-if="currentTheme === 'magazine'" class="quote-foliage-art" viewBox="0 0 180 140" aria-hidden="true">
            <g fill="none" stroke="#f0b26e" opacity="0.26">
              <circle cx="136" cy="90" r="50" stroke-width="1.4" />
              <circle cx="136" cy="90" r="40" stroke-width="1" opacity="0.7" />
              <circle cx="136" cy="90" r="30" stroke-width="1" opacity="0.7" />
              <circle cx="136" cy="90" r="18" fill="#e5865a" fill-opacity="0.35" stroke-width="1.2" />
              <circle cx="136" cy="90" r="4.5" fill="#fae2b4" stroke="none" />
            </g>
          </svg>
          <svg v-else-if="currentTheme === 'christmas'" class="quote-foliage-art" viewBox="0 0 180 140" aria-hidden="true">
            <g opacity="0.32">
              <path d="M 106 140 C 118 106 134 76 158 46" stroke="#6ec79a" stroke-width="1.8" fill="none" />
              <path d="M 122 104 L 106 94 M 126 96 L 146 94 M 134 80 L 118 70 M 142 68 L 160 66" stroke="#6ec79a" stroke-width="1.5" stroke-linecap="round" />
              <circle cx="128" cy="94" r="4.5" fill="#e55650" />
              <circle cx="137" cy="98" r="4" fill="#e55650" />
              <circle cx="133" cy="87" r="3.6" fill="#f3c56d" />
            </g>
          </svg>
          <svg v-else class="quote-foliage-art" viewBox="0 0 180 140" aria-hidden="true">
            <g fill="#4ca37e" opacity="0.24">
              <path d="M 118 140 C 122 102 136 68 156 38" stroke="#62bd96" stroke-width="1.8" fill="none" />
              <ellipse cx="122" cy="96" rx="16" ry="6.5" transform="rotate(-38 122 96)" />
              <ellipse cx="144" cy="86" rx="15" ry="6" transform="rotate(-12 144 86)" />
              <ellipse cx="132" cy="70" rx="15" ry="6" transform="rotate(-48 132 70)" />
              <ellipse cx="154" cy="62" rx="14" ry="5.5" transform="rotate(-18 154 62)" />
              <ellipse cx="148" cy="44" rx="12" ry="5" transform="rotate(-36 148 44)" />
              <path d="M 88 142 C 94 114 104 92 116 74" stroke="#62bd96" stroke-width="1.4" fill="none" />
              <ellipse cx="94" cy="112" rx="13" ry="5" transform="rotate(-42 94 112)" />
              <ellipse cx="110" cy="96" rx="12" ry="4.8" transform="rotate(-18 110 96)" />
            </g>
          </svg>

          <header class="quote-head">
            <span class="quote-eyebrow">
              <em class="quote-mark">“</em>
              <span>{{ activeThemeMeta.quoteLabel }}</span>
            </span>
            <button
              type="button"
              class="quote-sun-btn"
              aria-label="切换今日短句"
              title="换一句"
              @click.stop="cycleQuote"
            >
              <Sun :size="15" aria-hidden="true" />
            </button>
          </header>

          <p class="quote-body">
            <span>{{ currentQuote.line1 }}</span>
            <br />
            <span>{{ currentQuote.line2 }}</span>
          </p>

          <footer class="quote-foot">
            <span class="mood-pill">
              <i class="emerald-dot" aria-hidden="true" />
              <span>今日状态 · {{ currentQuote.mood }}</span>
            </span>
            <span class="mood-track" aria-hidden="true">
              <i class="mood-fill" :style="{ width: `${currentQuote.progress}%` }" />
            </span>
            <span class="quote-date">{{ Number(monthNum) }} 月 {{ Number(dayNum) }} 日 · {{ seasonName }}</span>
          </footer>
        </section>
      </div>
    </div>

    <!-- ======================== ROW 2: FEATURED ARTICLE (8 cols) + DIARY NOTEBOOK (4 cols) ======================== -->
    <div class="bento-row-mid">
      <!-- 2A. Featured Latest Published Article Horizontal Split Card -->
      <article class="aurora-card featured-post-card" aria-label="精选文章">
        <RouterLink
          class="featured-cover-box"
          :to="featuredArticle ? { name: 'post', params: { slug: featuredArticle.slug } } : { name: 'posts' }"
        >
          <img v-if="featuredArticle?.coverUrl" :src="featuredArticle.coverUrl" :alt="featuredArticle.coverAlt" loading="lazy" />
          <ValleyLandscapeArt v-else :theme="currentTheme" />
          <span class="cover-badge-left">精选文章</span>
          <span class="cover-badge-right" aria-hidden="true">
            <Bookmark :size="13" />
          </span>
        </RouterLink>

        <!-- Loading Skeleton Content -->
        <div v-if="postsLoading" class="featured-skeleton" aria-hidden="true">
          <div class="sk-line sk-line--sm" />
          <div class="sk-line sk-line--lg" />
          <div class="sk-line sk-line--md" />
          <div class="sk-line sk-line--md" />
        </div>

        <!-- Live Featured Article -->
        <div v-else-if="featuredArticle" class="featured-content">
          <div class="featured-top-meta">
            <span class="recommend-pill">最新更新 · {{ featuredArticle.category }}</span>
            <Bookmark :size="15" class="featured-bookmark" aria-hidden="true" />
          </div>

          <RouterLink :to="{ name: 'post', params: { slug: featuredArticle.slug } }" class="featured-title-link">
            <h2 class="featured-title">{{ featuredArticle.title }}</h2>
          </RouterLink>

          <p class="featured-excerpt">{{ featuredArticle.excerpt || '进入正文阅读完整内容。' }}</p>

          <div class="featured-footer">
            <div class="author-meta">
              <span class="mini-author-avatar" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="22" height="22">
                  <circle cx="12" cy="12" r="12" fill="#235449" />
                  <circle cx="15" cy="10" r="3.2" fill="#f7d388" />
                  <path d="M 0 18 L 8 12 L 15 16 L 24 11 L 24 24 L 0 24 Z" fill="#102c26" />
                </svg>
              </span>
              <span class="author-name">{{ SITE_BRAND_NAME }}</span>
              <span class="read-info">{{ featuredArticle.dateLabel }} · {{ featuredArticle.readMinutes }} 分钟阅读</span>
            </div>

            <RouterLink class="mint-solid-btn mint-solid-btn--sm" :to="{ name: 'post', params: { slug: featuredArticle.slug } }">
              <span>阅读全文</span>
              <ArrowRight :size="14" aria-hidden="true" />
            </RouterLink>
          </div>
        </div>

        <!-- Empty or Error State (Never fabricates fake posts) -->
        <div v-else class="featured-content">
          <div class="featured-top-meta">
            <span class="recommend-pill">{{ postsError ? '连接状态' : '文章归档' }}</span>
            <Bookmark :size="15" class="featured-bookmark" aria-hidden="true" />
          </div>

          <h2 class="featured-title">{{ postsError ? '暂未能读取已发布文章' : '还没有公开发布的文章' }}</h2>
          <p class="featured-excerpt">
            {{ postsError ? '请确认后端服务已启动，或点击右侧重试重新获取数据。' : '发布第一篇文章后，这里会自动展示最新精选内容与摘要。' }}
          </p>

          <div class="featured-footer">
            <span class="read-info">{{ SITE_BRAND_NAME }} · 文章空间</span>
            <button v-if="postsError" type="button" class="mint-solid-btn mint-solid-btn--sm" @click="loadHomeData">
              <RotateCw :size="13" aria-hidden="true" />
              <span>重新加载</span>
            </button>
            <RouterLink v-else class="mint-solid-btn mint-solid-btn--sm" :to="{ name: 'posts' }">
              <span>浏览文章页</span>
              <ArrowRight :size="14" aria-hidden="true" />
            </RouterLink>
          </div>
        </div>
      </article>

      <!-- 2B. Diary Warm Open Notebook Card (Preserves passcode privacy boundary) -->
      <RouterLink class="aurora-card diary-bento-card" :to="{ name: 'diary' }" aria-label="进入林间手记日记">
        <div class="diary-art-header">
          <NotebookStillLifeArt />
        </div>

        <div class="diary-copy-zone">
          <div class="diary-title-row">
            <h2 class="diary-card-title">日记</h2>
            <span class="diary-pen-chip" aria-hidden="true">
              <PenLine :size="12" />
            </span>
            <span class="diary-sub-badge">林间手记 · 口令</span>
          </div>
          <p class="diary-desc">记录此刻的心情与碎片</p>

          <div class="card-bottom-divider">
            <span>按月份翻阅日常短记</span>
            <span class="circle-go-arrow" aria-hidden="true">
              <ArrowRight :size="13" />
            </span>
          </div>
        </div>
      </RouterLink>
    </div>

    <!-- ======================== ROW 3: TOOL RESOURCES NEBULA (6 cols) + PERSONAL FILES AMBER (6 cols) ======================== -->
    <div class="bento-row-bottom">
      <!-- 3A. Tool Resources Nebula Card (Live public count from /api/resources) -->
      <RouterLink class="aurora-card nebula-tools-card" :to="{ name: 'resources' }">
        <span class="nebula-stardust" aria-hidden="true" />

        <div class="tools-icon-matrix" aria-hidden="true">
          <span class="glass-tile glass-tile--teal">
            <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.9">
              <rect x="4" y="4" width="16" height="16" rx="5" />
              <circle cx="12" cy="12" r="3.5" />
            </svg>
          </span>
          <span class="glass-tile glass-tile--mint">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
              <rect x="6" y="6" width="12" height="12" rx="3" />
            </svg>
          </span>
          <span class="glass-tile glass-tile--blue">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <line x1="12" y1="6" x2="12" y2="18" />
              <line x1="6" y1="12" x2="18" y2="12" />
            </svg>
          </span>
          <span class="glass-tile glass-tile--violet">
            <svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="1.9">
              <circle cx="12" cy="12" r="7" />
              <circle cx="12" cy="12" r="2.5" fill="currentColor" />
            </svg>
          </span>
        </div>

        <div class="bottom-card-main">
          <h2 class="bottom-card-title">工具收藏</h2>
          <p class="bottom-card-stat">
            <LayoutGrid :size="13" aria-hidden="true" />
            <span v-if="resourceCount !== null">
              <template v-if="resourceCount > 0">已公开收藏 <strong>{{ resourceCount }}</strong> 个</template>
              <template v-else>暂无公开收藏</template>
            </span>
            <span v-else>精选好用的软件与网页</span>
          </p>

          <div class="card-bottom-divider">
            <span>按用途与标签快速查找</span>
            <span class="circle-go-arrow" aria-hidden="true">
              <ArrowRight :size="13" />
            </span>
          </div>
        </div>
      </RouterLink>

      <!-- 3B. Personal Files Warm Amber Stardust Card (Preserves admin privacy boundary) -->
      <RouterLink class="aurora-card amber-files-card" :to="{ name: 'files' }">
        <span class="amber-stardust" aria-hidden="true" />

        <div class="folder-sculpture" aria-hidden="true">
          <svg viewBox="0 0 112 88" width="96" height="76">
            <defs>
              <linearGradient id="fd-back" x1="0" y1="0" x2="1" y2="1">
                <stop offset="0%" stop-color="#e3ba82" />
                <stop offset="100%" stop-color="#9e7240" />
              </linearGradient>
              <linearGradient id="fd-front" x1="0" y1="0" x2="0.8" y2="1">
                <stop offset="0%" stop-color="#f5e3c8" stop-opacity="0.92" />
                <stop offset="55%" stop-color="#d8be9a" stop-opacity="0.86" />
                <stop offset="100%" stop-color="#9fb39f" stop-opacity="0.84" />
              </linearGradient>
            </defs>
            <path
              d="M 10 20 C 10 15 14 12 19 12 L 42 12 L 50 20 L 92 20 C 97 20 100 23 100 28 L 100 72 C 100 76 96 80 92 80 L 19 80 C 14 80 10 76 10 72 Z"
              fill="url(#fd-back)"
            />
            <rect x="19" y="22" width="72" height="44" rx="5" fill="#efe9df" opacity="0.85" />
            <rect x="24" y="28" width="66" height="42" rx="5" fill="#ffffff" opacity="0.94" />
            <rect
              x="10"
              y="34"
              width="92"
              height="46"
              rx="8"
              fill="url(#fd-front)"
              stroke="#fff4df"
              stroke-opacity="0.55"
              stroke-width="1"
            />
          </svg>
          <span class="folder-lock-chip">
            <Lock :size="12" />
          </span>
        </div>

        <div class="bottom-card-main">
          <h2 class="bottom-card-title">个人文件</h2>
          <p class="bottom-card-stat">
            <Folder :size="13" aria-hidden="true" />
            <span>私有 · 需管理员登录后访问</span>
          </p>

          <div class="card-bottom-divider">
            <span>目录浏览与文件下载</span>
            <span class="circle-go-arrow" aria-hidden="true">
              <ArrowRight :size="13" />
            </span>
          </div>
        </div>
      </RouterLink>
    </div>
  </div>
</template>

<style scoped>
.aurora-home {
  display: grid;
  gap: 14px;
  padding-block: 4px 18px;
}

.emerald-dot {
  display: inline-block;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #67eba8;
  box-shadow: 0 0 10px rgb(103 235 168 / 88%);
  flex-shrink: 0;
}

.mint-solid-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 40px;
  padding: 0 20px;
  border: none;
  border-radius: 999px;
  background: var(--pill-highlight-bg);
  color: var(--pill-highlight-text);
  box-shadow: var(--pill-highlight-glow);
  font-size: 13.5px;
  font-weight: 750;
  cursor: pointer;
  transition: filter 0.22s ease;
  white-space: nowrap;
}

.mint-solid-btn:hover {
  filter: brightness(1.06);
}

.mint-solid-btn--sm {
  height: 36px;
  padding: 0 17px;
  font-size: 13px;
}

.frosted-ghost-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 40px;
  padding: 0 19px;
  border-radius: 999px;
  background: rgb(10 26 23 / 46%);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border: 1px solid rgb(228 242 234 / 32%);
  color: #f3faf6;
  font-size: 13.5px;
  font-weight: 650;
  transition: border-color 0.22s ease, background-color 0.22s ease;
}

.frosted-ghost-btn:hover {
  background: rgb(14 36 32 / 68%);
  border-color: rgb(245 206 132 / 64%);
}

/* ======================== ROW 1: HERO + RIGHT STACK ======================== */
.bento-row-top {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 14px;
  align-items: stretch;
}

.hero-valley-card {
  grid-column: span 7;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 344px;
  padding: 18px 24px 15px;
  color: #f4faf7;
}

.hero-art-bg {
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
}

.hero-top-row,
.hero-center-copy,
.hero-bottom-row {
  position: relative;
  z-index: 2;
}

.hero-top-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.hero-clock-block {
  user-select: none;
  -webkit-user-select: none;
}

.clock-line {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hero-clock-digits {
  font-family: var(--font-heading);
  font-size: clamp(32px, 3.5vw, 44px);
  font-weight: 780;
  line-height: 1;
  letter-spacing: 0.02em;
  font-variant-numeric: tabular-nums;
  color: #ffffff;
  text-shadow: 0 4px 18px rgb(0 0 0 / 28%);
}

.clock-sub {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 7px;
  padding-inline: 10px;
  border-left: 1px solid rgb(255 255 255 / 26%);
  border-right: 1px solid rgb(255 255 255 / 26%);
  font-size: 12px;
  color: rgb(235 246 240 / 82%);
  font-variant-numeric: tabular-nums;
}

.hero-glass-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 13px;
  border-radius: 999px;
  background: rgb(11 31 28 / 52%);
  backdrop-filter: blur(10px);
  border: 1px solid rgb(188 232 212 / 26%);
  color: #dff4ea;
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.hero-center-copy {
  margin-top: auto;
  padding-block: 14px;
  max-width: 430px;
}

.hero-headline {
  font-size: clamp(28px, 3vw, 37px);
  font-weight: 780;
  line-height: 1.28;
  letter-spacing: 0.03em;
  color: #ffffff;
  text-shadow: 0 4px 22px rgb(4 14 12 / 48%);
}

.gold-period {
  font-style: normal;
  color: #f3c16d;
}

.hero-subtitle {
  margin-top: 10px;
  font-size: 13.5px;
  line-height: 1.65;
  color: rgb(230 242 236 / 86%);
  text-shadow: 0 2px 10px rgb(0 0 0 / 38%);
}

.hero-btn-group {
  display: flex;
  flex-wrap: wrap;
  gap: 11px;
  margin-top: 20px;
}

.home-theme--manual .hero-clock-digits,
.home-theme--manual .clock-sub,
.home-theme--manual .hero-glass-chip,
.home-theme--manual .quote-eyebrow {
  font-family: var(--font-code);
}

.home-theme--manual .hero-valley-card .mint-solid-btn {
  background: linear-gradient(135deg, #d6ecff 0%, #9fd2ff 100%);
  color: #082038;
  box-shadow: 0 6px 22px rgb(128 198 255 / 32%);
}

.home-theme--magazine .hero-headline,
.home-theme--magazine .quote-body,
.home-theme--magazine .featured-title {
  font-family: var(--font-ui-serif);
}

.home-theme--magazine .hero-valley-card .mint-solid-btn {
  background: linear-gradient(135deg, #fce7d2 0%, #f0c297 100%);
  color: #29140c;
  box-shadow: 0 6px 22px rgb(240 188 134 / 30%);
}

.home-theme--christmas .hero-valley-card .mint-solid-btn {
  background: linear-gradient(135deg, #fae5b8 0%, #efc372 100%);
  color: #221809;
  box-shadow: 0 6px 22px rgb(242 197 114 / 34%);
}

.hero-valley-card .mint-solid-btn {
  background: linear-gradient(135deg, #dcf8ea 0%, #b7eed3 100%);
  color: #09261d;
  box-shadow: 0 6px 22px rgb(156 238 198 / 32%);
}

.hero-bottom-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid rgb(255 255 255 / 12%);
}

.hero-stat-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgb(8 22 20 / 56%);
  backdrop-filter: blur(8px);
  border: 1px solid rgb(255 255 255 / 14%);
  font-size: 12px;
  color: rgb(228 240 234 / 88%);
}

.hero-stat-pill strong {
  color: #ffffff;
  font-weight: 700;
}

.stat-leaf {
  color: #7de8b4;
}

.hero-caption {
  font-size: 12px;
  letter-spacing: 0.08em;
  color: rgb(236 244 238 / 76%);
}

/* ---- Right 5-Col Stack ---- */
.right-side-stack {
  grid-column: span 5;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.recent-list-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 14px 18px 10px;
}

.card-bar {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.bar-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 700;
}

.bar-more-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-muted);
  transition: color 0.2s ease;
}

.bar-more-link:hover {
  color: var(--color-accent);
}

.recent-skeletons {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 10px;
  flex: 1;
}

.recent-skeleton-row,
.sk-line {
  border-radius: 10px;
  background: linear-gradient(
    90deg,
    color-mix(in srgb, var(--color-accent-soft) 45%, transparent) 25%,
    color-mix(in srgb, var(--color-accent-soft) 85%, transparent) 50%,
    color-mix(in srgb, var(--color-accent-soft) 45%, transparent) 75%
  );
  background-size: 200% 100%;
  animation: aurora-shimmer 1.6s ease-in-out infinite;
}

.recent-skeleton-row {
  height: 44px;
}

@keyframes aurora-shimmer {
  0% { background-position: 100% 0; }
  100% { background-position: -100% 0; }
}

.recent-fallback-box {
  position: relative;
  z-index: 1;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 132px;
  color: var(--color-muted);
  font-size: 13px;
}

.empty-icon {
  color: var(--color-accent);
  opacity: 0.72;
}

.mini-retry-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 13px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-accent-soft);
  color: var(--color-text);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.mini-retry-btn:hover {
  border-color: var(--aurora-gold);
  color: var(--color-accent);
}

.recent-rows {
  position: relative;
  z-index: 1;
  display: grid;
  padding: 0;
  margin: 0;
  list-style: none;
}

.recent-row-item + .recent-row-item {
  border-top: 1px solid color-mix(in srgb, var(--color-border) 55%, transparent);
}

.recent-row-link {
  display: grid;
  grid-template-columns: 60px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding-block: 7px;
}

.recent-thumb {
  width: 60px;
  height: 38px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid color-mix(in srgb, var(--aurora-gold) 28%, var(--color-border));
  background: var(--color-image-placeholder);
}

.recent-thumb img,
.recent-thumb svg {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.recent-info {
  min-width: 0;
}

.recent-item-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 700;
  line-height: 1.35;
  transition: color 0.2s ease;
}

.recent-row-link:hover .recent-item-title {
  color: var(--color-accent);
}

.recent-item-meta {
  display: block;
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
}

.category-chip {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 650;
  border: 1px solid transparent;
  white-space: nowrap;
}

.tag--essay {
  color: #eab975;
  background: rgb(234 185 117 / 12%);
  border-color: rgb(234 185 117 / 36%);
}

.tag--tech {
  color: #7ec4f2;
  background: rgb(126 196 242 / 12%);
  border-color: rgb(126 196 242 / 36%);
}

.tag--life {
  color: #82dba8;
  background: rgb(130 219 168 / 12%);
  border-color: rgb(130 219 168 / 36%);
}

:global(:root[data-color-mode='light']) .tag--essay { color: #9c6218; }
:global(:root[data-color-mode='light']) .tag--tech { color: #1d5d96; }
:global(:root[data-color-mode='light']) .tag--life { color: #1c6b45; }

/* ---- Daily Quote / Status Card ---- */
.daily-quote-card {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 9px;
  padding: 13px 18px 12px;
  cursor: pointer;
}

.quote-foliage-art {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 175px;
  height: 136px;
  pointer-events: none;
  z-index: 0;
}

.quote-head,
.quote-body,
.quote-foot {
  position: relative;
  z-index: 1;
}

.quote-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.quote-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 650;
  color: var(--color-muted);
}

.quote-mark {
  font-family: Georgia, serif;
  font-style: normal;
  font-size: 17px;
  line-height: 1;
  color: var(--color-accent);
}

.quote-sun-btn {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  transition: color 0.2s ease, transform 0.35s ease;
}

.quote-sun-btn:hover {
  color: var(--aurora-gold);
  transform: rotate(45deg);
}

.quote-body {
  font-size: 15.5px;
  font-weight: 700;
  line-height: 1.62;
  letter-spacing: 0.02em;
}

.quote-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 8px;
  border-top: 1px solid color-mix(in srgb, var(--color-border) 50%, transparent);
  font-size: 11.5px;
  color: var(--color-muted);
}

.mood-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 10px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--color-accent-soft) 80%, transparent);
  color: var(--color-text);
  font-weight: 600;
  white-space: nowrap;
}

.mood-track {
  flex: 1;
  height: 4px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--color-border) 65%, transparent);
  overflow: hidden;
}

.mood-fill {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #5ce6a0, var(--aurora-gold));
  transition: width 0.35s ease;
}

.quote-date {
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

/* ======================== ROW 2: FEATURED ARTICLE (8 cols) + DIARY (4 cols) ======================== */
.bento-row-mid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 14px;
}

.featured-post-card {
  grid-column: span 8;
  display: grid;
  grid-template-columns: 37% minmax(0, 1fr);
  gap: 18px;
  padding: 13px 20px 13px 13px;
  align-items: center;
}

.featured-cover-box {
  position: relative;
  z-index: 1;
  display: block;
  width: 100%;
  height: 100%;
  min-height: 166px;
  border-radius: 13px;
  overflow: hidden;
  border: 1px solid color-mix(in srgb, var(--aurora-gold) 26%, var(--color-border));
}

.featured-cover-box img,
.featured-cover-box :deep(svg) {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-badge-left {
  position: absolute;
  top: 11px;
  left: 11px;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgb(10 26 23 / 62%);
  backdrop-filter: blur(8px);
  border: 1px solid rgb(255 255 255 / 20%);
  color: #f2faf6;
  font-size: 11px;
  font-weight: 650;
}

.cover-badge-right {
  position: absolute;
  top: 11px;
  right: 11px;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: rgb(10 26 23 / 54%);
  backdrop-filter: blur(8px);
  border: 1px solid rgb(255 255 255 / 18%);
  color: #e6f5ee;
}

.featured-skeleton {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 12px;
}

.sk-line--sm { width: 110px; height: 22px; }
.sk-line--lg { width: 78%; height: 28px; }
.sk-line--md { width: 92%; height: 16px; }

.featured-content {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 11px;
  min-width: 0;
  padding-block: 4px;
}

.featured-top-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.recommend-pill {
  padding: 3px 11px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--color-accent-soft) 85%, transparent);
  border: 1px solid color-mix(in srgb, var(--color-accent) 22%, transparent);
  color: var(--color-accent);
  font-size: 11.5px;
  font-weight: 650;
}

.featured-bookmark {
  color: var(--color-muted);
  opacity: 0.7;
}

.featured-title {
  font-size: clamp(20px, 2.2vw, 24px);
  font-weight: 780;
  line-height: 1.35;
  transition: color 0.2s ease;
}

.featured-title-link:hover .featured-title {
  color: var(--color-accent);
}

.featured-excerpt {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  font-size: 13.5px;
  line-height: 1.68;
  color: var(--color-muted);
}

.featured-footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 4px;
}

.author-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
}

.mini-author-avatar svg {
  display: block;
  border-radius: 50%;
}

.author-name {
  font-weight: 700;
}

.read-info {
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
}

.diary-bento-card {
  grid-column: span 4;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.diary-art-header {
  position: relative;
  z-index: 1;
  height: 106px;
  overflow: hidden;
}

.diary-copy-zone {
  position: relative;
  z-index: 2;
  padding: 0 18px 13px;
}

.diary-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.diary-card-title {
  font-size: 19px;
  font-weight: 760;
}

.diary-pen-chip {
  display: grid;
  place-items: center;
  width: 21px;
  height: 21px;
  border-radius: 6px;
  background: color-mix(in srgb, var(--color-accent) 18%, var(--color-accent-soft));
  color: var(--color-accent);
}

.diary-sub-badge {
  font-size: 12px;
  color: var(--color-muted);
}

.diary-desc {
  margin-top: 4px;
  font-size: 12.8px;
  color: var(--color-muted);
}

.card-bottom-divider {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid color-mix(in srgb, var(--color-border) 55%, transparent);
  font-size: 12px;
  color: var(--color-muted);
}

.circle-go-arrow {
  display: grid;
  place-items: center;
  width: 25px;
  height: 25px;
  border-radius: 50%;
  border: 1px solid color-mix(in srgb, var(--color-border) 85%, white);
  color: var(--color-text);
  transition: border-color 0.22s ease, background-color 0.22s ease;
}

.aurora-card:hover .circle-go-arrow {
  border-color: var(--aurora-gold);
  background: color-mix(in srgb, var(--color-accent-soft) 75%, transparent);
}

/* ======================== ROW 3: TOOLS NEBULA (6 cols) + FILES AMBER (6 cols) ======================== */
.bento-row-bottom {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 14px;
}

.nebula-tools-card,
.amber-files-card {
  grid-column: span 6;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 18px;
  padding: 14px 20px;
}

:global(:root[data-color-mode='dark']) .nebula-tools-card {
  background:
    radial-gradient(90% 120% at 88% 30%, rgb(92 84 214 / 30%), transparent 64%),
    radial-gradient(75% 100% at 15% 50%, rgb(46 138 186 / 24%), transparent 62%),
    linear-gradient(155deg, rgb(16 32 48 / 86%), rgb(11 21 34 / 90%));
}

:global(:root[data-color-mode='dark']) .amber-files-card {
  background:
    radial-gradient(95% 120% at 86% 35%, rgb(214 134 54 / 30%), transparent 65%),
    radial-gradient(70% 95% at 18% 55%, rgb(168 116 58 / 20%), transparent 62%),
    linear-gradient(155deg, rgb(34 29 24 / 86%), rgb(18 19 18 / 90%));
}

.nebula-stardust,
.amber-stardust {
  position: absolute;
  inset: 0;
  pointer-events: none;
  z-index: 0;
  background-image:
    radial-gradient(1.3px 1.3px at 72% 28%, rgb(255 255 255 / 55%), transparent),
    radial-gradient(1.5px 1.5px at 84% 62%, rgb(255 236 196 / 52%), transparent),
    radial-gradient(1px 1px at 62% 74%, rgb(255 255 255 / 42%), transparent),
    radial-gradient(1.2px 1.2px at 91% 24%, rgb(255 240 200 / 48%), transparent);
}

.tools-icon-matrix {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: repeat(2, 42px);
  gap: 9px;
}

.glass-tile {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  border: 1px solid rgb(255 255 255 / 26%);
  box-shadow: 0 8px 18px -6px rgb(0 0 0 / 35%), inset 0 1px 0 rgb(255 255 255 / 35%);
  transition: filter 0.25s ease;
}

.nebula-tools-card:hover .glass-tile {
  filter: brightness(1.08);
}

.glass-tile--teal { background: linear-gradient(135deg, #4cb89f, #2b7a72); color: #f2fffb; }
.glass-tile--mint { background: linear-gradient(135deg, #62c99d, #36876a); color: #f2fff9; }
.glass-tile--blue { background: linear-gradient(135deg, #4e8df5, #2f5db8); color: #f2f7ff; }
.glass-tile--violet { background: linear-gradient(135deg, #8f5cf6, #5d34b8); color: #f8f3ff; }

.folder-sculpture {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
  width: 96px;
  height: 82px;
}

.folder-lock-chip {
  position: absolute;
  top: 2px;
  right: 2px;
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 7px;
  background: rgb(28 24 19 / 64%);
  backdrop-filter: blur(6px);
  border: 1px solid rgb(245 212 152 / 36%);
  color: #f5d69b;
}

.bottom-card-main {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.bottom-card-title {
  font-size: 19px;
  font-weight: 760;
}

.bottom-card-stat {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin-top: 6px;
  font-size: 13px;
  color: var(--color-muted);
}

.bottom-card-stat strong {
  color: var(--color-text);
}

@media (max-width: 980px) {
  .hero-valley-card,
  .right-side-stack,
  .featured-post-card,
  .diary-bento-card,
  .nebula-tools-card,
  .amber-files-card {
    grid-column: span 12;
  }
  .hero-valley-card {
    min-height: 360px;
  }
}

@media (max-width: 640px) {
  .aurora-home { gap: 14px; }
  .hero-valley-card { padding: 18px 18px 16px; min-height: 336px; }
  .hero-glass-chip { display: none; }
  .featured-post-card { grid-template-columns: 1fr; padding: 14px; gap: 14px; }
  .featured-cover-box { min-height: 168px; }
  .nebula-tools-card, .amber-files-card { padding: 16px 18px; gap: 16px; }
  .mood-track { display: none; }
}
</style>
