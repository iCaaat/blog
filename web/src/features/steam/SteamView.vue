<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ArrowLeft,
  ArrowUpRight,
  Clock,
  ExternalLink,
  Gamepad2,
  Globe,
  Heart,
  LockKeyhole,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Sparkles,
  Trash2,
} from '@lucide/vue'
import { ElButton, ElDialog, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import { RouterLink } from 'vue-router'
import { adminSession } from '../admin/adminSession.js'
import {
  addSteamWatchlist,
  listSteamWatchlist,
  readSteamAccount,
  readSteamAppDetail,
  readSteamFeatured,
  refreshSteamAccount,
  refreshSteamWatchlist,
  removeSteamWatchlist,
  searchSteamGames,
  unlockSteam,
  updateSteamWatchlist,
} from './steamApi.js'
import {
  COMPARE_REGIONS,
  STEAM_REGIONS,
  centsToAmountInput,
  filterAndSortWatchlist,
  formatDateTimeShort,
  formatPlaytimeHours,
  parseAmountToCents,
  parseSteamAppInput,
  regionLabel,
  regionSymbol,
} from './steamUtils.js'

const loading = ref(true)
const locked = ref(false)
const authorized = ref(false)
const passcode = ref('')
const unlocking = ref(false)
const unlockError = ref('')
const loadError = ref('')
const isAdmin = computed(() => Boolean(adminSession.user?.username))

// Account overview state
const account = ref(null)
const accountRefreshing = ref(false)
const gameTab = ref('recent')

// Search & price lookup state
const searchQuery = ref('')
const searchRegion = ref('CN')
const searching = ref(false)
const searchError = ref('')
const searchResults = ref([])
const hasSearched = ref(false)

// Featured catalog state
const featured = ref(null)
const featuredTab = ref('topSellers')
const featuredLoading = ref(false)
const featuredError = ref('')

const activeCatalogGames = computed(() => {
  if (hasSearched.value) return searchResults.value
  const catalog = featured.value
  if (!catalog) return []
  return Array.isArray(catalog[featuredTab.value]) ? catalog[featuredTab.value] : []
})

// Watchlist state
const watchlist = ref([])
const watchlistRefreshing = ref(false)
const watchFilter = ref('all')
const watchSort = ref('newest')
const watchKeyword = ref('')
const quickAddInput = ref('')
const quickAdding = ref(false)
const busyAppId = ref(null)

// Multi-region comparison dialog
const compareOpen = ref(false)
const compareLoading = ref(false)
const compareTarget = ref(null)
const compareRows = ref([])

// Edit / add watchlist dialog
const editOpen = ref(false)
const editMode = ref('edit') // 'add' | 'edit'
const editSaving = ref(false)
const editForm = reactive({
  appId: 0,
  name: '',
  region: 'CN',
  targetAmount: '',
  note: '',
})

const watchedAppIds = computed(() => new Set(watchlist.value.map(item => item.appId)))

const activeAccountGames = computed(() => {
  if (!account.value) return []
  return gameTab.value === 'top' ? (account.value.topGames || []) : (account.value.recentGames || [])
})

const watchStats = computed(() => {
  const total = watchlist.value.length
  const discounted = watchlist.value.filter(i => i.discountPercent > 0).length
  const targetReached = watchlist.value.filter(i => i.targetReached).length
  return { total, discounted, targetReached }
})

const visibleWatchlist = computed(() => filterAndSortWatchlist(watchlist.value, {
  filter: watchFilter.value,
  sort: watchSort.value,
  keyword: watchKeyword.value,
}))

async function loadInitial() {
  loading.value = true
  loadError.value = ''
  try {
    const [acc, list] = await Promise.all([readSteamAccount(), listSteamWatchlist()])
    account.value = acc
    watchlist.value = Array.isArray(list) ? list : []
    locked.value = false
    authorized.value = true
    if (acc?.profile && !acc.recentGames?.length && acc.topGames?.length) {
      gameTab.value = 'top'
    }
    loadFeatured('', false)
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
    } else {
      loadError.value = error?.message || '读取 Steam 数据失败，请稍后重试'
    }
  } finally {
    loading.value = false
  }
}

async function handleUnlock() {
  if (unlocking.value || !passcode.value.trim()) return
  unlocking.value = true
  unlockError.value = ''
  try {
    await unlockSteam(passcode.value)
    passcode.value = ''
    await loadInitial()
  } catch (error) {
    unlockError.value = error?.message || '口令验证失败'
  } finally {
    unlocking.value = false
  }
}

async function handleRefreshAccount() {
  if (accountRefreshing.value) return
  accountRefreshing.value = true
  try {
    account.value = await refreshSteamAccount()
    if (account.value?.stale && account.value?.warning) {
      ElMessage.warning(account.value.warning)
    } else {
      ElMessage.success('账号数据已更新')
    }
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    ElMessage.error(error?.message || '刷新账号数据失败')
  } finally {
    accountRefreshing.value = false
  }
}

async function loadFeatured(region = searchRegion.value, forceRefresh = false) {
  featuredLoading.value = true
  featuredError.value = ''
  try {
    const res = await readSteamFeatured(region, forceRefresh)
    featured.value = res
    if (!hasSearched.value && res?.region) {
      searchRegion.value = res.region
    }
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    featuredError.value = error?.message || '热门榜单加载失败，请稍后重试'
  } finally {
    featuredLoading.value = false
  }
}

function resetToFeatured() {
  searchQuery.value = ''
  hasSearched.value = false
  searchResults.value = []
  searchError.value = ''
  if (featured.value?.region !== searchRegion.value) {
    loadFeatured(searchRegion.value, false)
  }
}

async function handleSearch() {
  const q = searchQuery.value.trim()
  if (!q) {
    resetToFeatured()
    return
  }
  if (searching.value) return
  searching.value = true
  searchError.value = ''
  hasSearched.value = true
  try {
    const res = await searchSteamGames(q, searchRegion.value)
    searchResults.value = Array.isArray(res?.items) ? res.items : []
    if (res?.region) searchRegion.value = res.region
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    searchResults.value = []
    searchError.value = error?.message || '查价失败，请稍后重试'
  } finally {
    searching.value = false
  }
}

async function switchSearchRegion(code) {
  if (searchRegion.value === code) return
  searchRegion.value = code
  if (hasSearched.value && searchQuery.value.trim()) {
    await handleSearch()
  } else {
    await loadFeatured(code, false)
  }
}

function lookupGameFromAccount(game) {
  searchQuery.value = String(game.appId)
  handleSearch()
  const el = document.getElementById('steam-search-section')
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

async function quickWatch(appId, region = searchRegion.value) {
  if (busyAppId.value !== null) return
  busyAppId.value = appId
  try {
    const saved = await addSteamWatchlist({ appId, region })
    upsertWatchItem(saved)
    syncSearchCardWatchState(saved)
    ElMessage.success(`已关注「${saved.name}」`)
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    ElMessage.error(error?.message || '添加关注失败')
  } finally {
    busyAppId.value = null
  }
}

async function handleQuickAdd() {
  const parsed = parseSteamAppInput(quickAddInput.value)
  if (parsed.type === 'empty') return
  if (parsed.type !== 'appId') {
    searchQuery.value = parsed.query
    await handleSearch()
    const el = document.getElementById('steam-search-section')
    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
    ElMessage.info('已为你按关键词查价，可在结果中点击「加入关注」')
    return
  }
  quickAdding.value = true
  try {
    const saved = await addSteamWatchlist({ appId: parsed.appId, region: searchRegion.value })
    upsertWatchItem(saved)
    quickAddInput.value = ''
    ElMessage.success(`已关注「${saved.name}」`)
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    ElMessage.error(error?.message || '添加关注失败')
  } finally {
    quickAdding.value = false
  }
}

function openAddDialog(game) {
  editMode.value = 'add'
  Object.assign(editForm, {
    appId: game.appId,
    name: game.name,
    region: game.region || searchRegion.value,
    targetAmount: '',
    note: '',
  })
  editOpen.value = true
}

function openEditDialog(item) {
  editMode.value = 'edit'
  Object.assign(editForm, {
    appId: item.appId,
    name: item.name,
    region: item.region || 'CN',
    targetAmount: centsToAmountInput(item.targetCents),
    note: item.note || '',
  })
  editOpen.value = true
}

async function saveWatchDialog() {
  if (editSaving.value) return
  const targetCents = parseAmountToCents(editForm.targetAmount)
  if (Number.isNaN(targetCents)) {
    ElMessage.warning('期望价格式不正确，请输入非负数字（最多两位小数）')
    return
  }
  editSaving.value = true
  try {
    let saved
    if (editMode.value === 'add') {
      saved = await addSteamWatchlist({
        appId: editForm.appId,
        region: editForm.region,
        targetCents,
        note: editForm.note.trim(),
      })
    } else {
      saved = await updateSteamWatchlist(editForm.appId, {
        region: editForm.region,
        targetCents,
        clearTarget: targetCents === null,
        note: editForm.note.trim(),
      })
    }
    upsertWatchItem(saved)
    syncSearchCardWatchState(saved)
    editOpen.value = false
    ElMessage.success(editMode.value === 'add' ? '已加入关注清单' : '关注信息已更新')
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      editOpen.value = false
      return
    }
    ElMessage.error(error?.message || '保存失败')
  } finally {
    editSaving.value = false
  }
}

async function handleRemoveWatch(item) {
  try {
    await ElMessageBox.confirm(`确定移除关注「${item.name}」吗？`, '移除关注', {
      confirmButtonText: '移除',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  busyAppId.value = item.appId
  try {
    await removeSteamWatchlist(item.appId)
    watchlist.value = watchlist.value.filter(row => row.appId !== item.appId)
    searchResults.value = searchResults.value.map(card => (
      card.appId === item.appId
        ? { ...card, watched: false, watchedLowestCents: null, watchedTargetCents: null }
        : card
    ))
    ElMessage.success('已移除关注')
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    ElMessage.error(error?.message || '移除失败')
  } finally {
    busyAppId.value = null
  }
}

async function handleRefreshWatchlist() {
  if (watchlistRefreshing.value || !watchlist.value.length) return
  watchlistRefreshing.value = true
  try {
    const res = await refreshSteamWatchlist()
    watchlist.value = Array.isArray(res?.items) ? res.items : watchlist.value
    if (res?.failed > 0) {
      ElMessage.warning(`已刷新 ${res.updated} 款，${res.failed} 款暂时无法获取价格`)
    } else {
      ElMessage.success(`已刷新全部 ${res.updated} 款关注游戏价格`)
    }
  } catch (error) {
    if (error?.status === 401) {
      locked.value = true
      authorized.value = false
      return
    }
    ElMessage.error(error?.message || '刷新价格失败')
  } finally {
    watchlistRefreshing.value = false
  }
}

async function openCompare(game) {
  compareTarget.value = { appId: game.appId, name: game.name, headerImage: game.headerImage }
  compareRows.value = COMPARE_REGIONS.map(code => ({ region: code, status: 'loading', data: null, error: '' }))
  compareOpen.value = true
  compareLoading.value = true

  await Promise.all(COMPARE_REGIONS.map(async (code, idx) => {
    try {
      const detail = await readSteamAppDetail(game.appId, code)
      compareRows.value[idx] = { region: code, status: 'ok', data: detail, error: '' }
    } catch (error) {
      compareRows.value[idx] = { region: code, status: 'error', data: null, error: error?.message || '查询失败' }
    }
  }))
  compareLoading.value = false
}

function upsertWatchItem(saved) {
  const index = watchlist.value.findIndex(item => item.appId === saved.appId)
  if (index >= 0) {
    watchlist.value.splice(index, 1, saved)
  } else {
    watchlist.value.unshift(saved)
  }
}

function syncSearchCardWatchState(saved) {
  searchResults.value = searchResults.value.map(card => (
    card.appId === saved.appId
      ? {
        ...card,
        watched: true,
        watchedLowestCents: saved.lowestCents,
        watchedTargetCents: saved.targetCents,
      }
      : card
  ))
}

onMounted(loadInitial)
</script>

<template>
  <section class="steam-page">
    <!-- Loading -->
    <div v-if="loading" class="aurora-card state-card" role="status">
      <Gamepad2 :size="24" class="spin-soft" aria-hidden="true" />
      <p>正在连接 Steam 游戏库…</p>
    </div>

    <!-- Passcode Lock -->
    <div v-else-if="locked" class="aurora-card lock-card">
      <span class="lock-icon" aria-hidden="true">
        <LockKeyhole :size="24" />
      </span>
      <h1>Steam 游戏库</h1>
      <p class="lock-desc">请输入访问口令以查看账号数据、多区查价与关注清单。</p>
      <form class="lock-form" @submit.prevent="handleUnlock">
        <ElInput
          v-model="passcode"
          type="password"
          show-password
          placeholder="请输入 Steam 访问口令"
          autocomplete="current-password"
          :disabled="unlocking"
        />
        <ElButton native-type="submit" type="primary" :loading="unlocking" :disabled="!passcode.trim()">
          进入
        </ElButton>
      </form>
      <p v-if="unlockError" class="lock-error" role="alert">{{ unlockError }}</p>
    </div>

    <!-- Fatal Load Error -->
    <div v-else-if="loadError" class="aurora-card state-card" role="alert">
      <p>{{ loadError }}</p>
      <ElButton type="primary" @click="loadInitial">重新加载</ElButton>
    </div>

    <!-- Authorized Main Content -->
    <div v-else-if="authorized" class="steam-content">
      <header class="page-head">
        <div>
          <h1 class="page-title"><Gamepad2 :size="26" aria-hidden="true" /> Steam 游戏库</h1>
          <p class="page-sub">账号时长看板、多区实时查价与关注盯价清单</p>
        </div>
        <div class="head-actions">
          <RouterLink v-if="isAdmin" class="ghost-link" :to="{ name: 'admin-steam' }">
            配置账号 <ArrowUpRight :size="14" aria-hidden="true" />
          </RouterLink>
        </div>
      </header>

      <!-- 1. Account Dashboard -->
      <section class="aurora-card section-card" aria-labelledby="steam-account-heading">
        <div class="section-head">
          <h2 id="steam-account-heading" class="section-title">账号数据</h2>
          <div v-if="account?.configured" class="section-tools">
            <span v-if="account.fetchedAt" class="muted-meta">
              {{ account.stale ? '缓存' : '更新于' }} {{ formatDateTimeShort(account.fetchedAt) }}
            </span>
            <ElButton size="small" :loading="accountRefreshing" @click="handleRefreshAccount">
              <RefreshCw :size="14" :class="{ spinning: accountRefreshing }" aria-hidden="true" />
              <span>刷新</span>
            </ElButton>
          </div>
        </div>

        <div v-if="!account?.configured" class="empty-inline">
          <p>尚未在管理后台启用 Steam 账号数据，你仍可直接在下方查价和添加关注游戏。</p>
          <RouterLink v-if="isAdmin" class="ghost-link" :to="{ name: 'admin-steam' }">
            前往配置 <ArrowUpRight :size="14" />
          </RouterLink>
        </div>

        <template v-else>
          <p v-if="account.warning" class="warn-banner" role="status">{{ account.warning }}</p>

          <div v-if="account.profile" class="profile-row">
            <img
              v-if="account.profile.avatarUrl"
              :src="account.profile.avatarUrl"
              :alt="account.profile.personaName"
              class="profile-avatar"
              loading="lazy"
            />
            <div class="profile-info">
              <div class="profile-name-line">
                <strong class="profile-name">{{ account.profile.personaName }}</strong>
                <span v-if="account.profile.steamLevel !== null" class="level-badge">
                  Lv. {{ account.profile.steamLevel }}
                </span>
                <span class="state-badge" :class="`state-${account.profile.currentGameName ? 'game' : (account.profile.personaState > 0 ? 'on' : 'off')}`">
                  {{ account.profile.currentGameName ? `正在游玩 · ${account.profile.currentGameName}` : account.profile.personaStateLabel }}
                </span>
              </div>
              <div class="profile-meta">
                <code>{{ account.profile.steamId }}</code>
                <a :href="account.profile.profileUrl" target="_blank" rel="noopener noreferrer" class="ext-link">
                  Steam 主页 <ExternalLink :size="12" aria-hidden="true" />
                </a>
              </div>
            </div>
          </div>

          <div v-if="account.stats?.libraryPublic" class="stats-grid">
            <div class="stat-box">
              <span>拥有游戏</span>
              <strong>{{ account.stats.totalGames }}</strong>
            </div>
            <div class="stat-box">
              <span>累计游玩</span>
              <strong>{{ account.stats.totalPlaytimeHours }}<small> h</small></strong>
            </div>
            <div class="stat-box">
              <span>近两周游玩</span>
              <strong>{{ account.stats.recent2WeeksHours }}<small> h</small></strong>
            </div>
            <div class="stat-box">
              <span>未游玩（吃灰）</span>
              <strong>{{ account.stats.unplayedGames }}<small> · {{ account.stats.unplayedPercent }}%</small></strong>
            </div>
          </div>

          <div v-if="account.stats?.libraryPublic && (account.recentGames?.length || account.topGames?.length)" class="games-shelf">
            <div class="tab-bar" role="tablist" aria-label="账号游戏列表">
              <button
                type="button"
                role="tab"
                :aria-selected="gameTab === 'recent'"
                class="pill-tab"
                :class="{ active: gameTab === 'recent' }"
                @click="gameTab = 'recent'"
              >
                最近游玩
              </button>
              <button
                type="button"
                role="tab"
                :aria-selected="gameTab === 'top'"
                class="pill-tab"
                :class="{ active: gameTab === 'top' }"
                @click="gameTab = 'top'"
              >
                总时长排行
              </button>
            </div>

            <div class="account-games-grid">
              <article v-for="game in activeAccountGames" :key="game.appId" class="mini-game-card">
                <img :src="game.headerImage" :alt="game.name" class="mini-cover" loading="lazy" />
                <div class="mini-body">
                  <h3 class="mini-name" :title="game.name">{{ game.name }}</h3>
                  <p class="mini-time">
                    <Clock :size="12" aria-hidden="true" />
                    <span>总 {{ formatPlaytimeHours(game.playtimeForeverMinutes) }}</span>
                    <template v-if="game.playtime2WeeksMinutes > 0">
                      · 近两周 {{ formatPlaytimeHours(game.playtime2WeeksMinutes) }}
                    </template>
                  </p>
                  <div class="mini-actions">
                    <button type="button" class="mini-btn" @click="lookupGameFromAccount(game)">查价</button>
                    <button
                      v-if="!watchedAppIds.has(game.appId)"
                      type="button"
                      class="mini-btn"
                      :disabled="busyAppId === game.appId"
                      @click="quickWatch(game.appId)"
                    >
                      + 关注
                    </button>
                    <span v-else class="watched-chip">已关注</span>
                  </div>
                </div>
              </article>
            </div>
          </div>
        </template>
      </section>

      <!-- 2. Search & Live Price Lookup -->
      <section id="steam-search-section" class="aurora-card section-card" aria-labelledby="steam-search-heading">
        <div class="section-head">
          <h2 id="steam-search-heading" class="section-title">游戏查价</h2>
          <div class="region-pills" role="radiogroup" aria-label="查价区服">
            <button
              v-for="region in STEAM_REGIONS"
              :key="region.code"
              type="button"
              role="radio"
              :aria-checked="searchRegion === region.code"
              class="region-pill"
              :class="{ active: searchRegion === region.code }"
              @click="switchSearchRegion(region.code)"
            >
              {{ region.label }}
            </button>
          </div>
        </div>

        <form class="search-bar" @submit.prevent="handleSearch">
          <ElInput
            v-model="searchQuery"
            clearable
            placeholder="输入中英文游戏名、AppID（如 1245620）或 Steam 商店链接…"
            :disabled="searching"
            @clear="resetToFeatured"
          >
            <template #prefix><Search :size="15" aria-hidden="true" /></template>
          </ElInput>
          <ElButton native-type="submit" type="primary" :loading="searching" :disabled="!searchQuery.trim()">
            查价
          </ElButton>
        </form>

        <div v-if="hasSearched" class="catalog-bar">
          <span class="muted-meta">
            {{ searching ? '正在查价…' : `查价结果 · 共 ${searchResults.length} 款` }}
          </span>
          <button type="button" class="back-featured-btn" @click="resetToFeatured">
            <ArrowLeft :size="13" aria-hidden="true" />
            <span>返回热门榜单</span>
          </button>
        </div>
        <div v-else class="catalog-bar">
          <div class="tab-bar" role="tablist" aria-label="热门游戏榜单">
            <button
              v-for="tab in [
                { id: 'topSellers', label: '热销榜' },
                { id: 'specials', label: '特惠精选' },
                { id: 'newReleases', label: '热门新品' },
              ]"
              :key="tab.id"
              type="button"
              role="tab"
              :aria-selected="featuredTab === tab.id"
              class="pill-tab"
              :class="{ active: featuredTab === tab.id }"
              @click="featuredTab = tab.id"
            >
              {{ tab.label }}
            </button>
          </div>
          <div class="section-tools">
            <span v-if="featured?.fetchedAt" class="muted-meta">
              {{ regionLabel(featured.region) }} · 更新于 {{ formatDateTimeShort(featured.fetchedAt) }}
            </span>
            <ElButton size="small" :loading="featuredLoading" @click="loadFeatured(searchRegion, true)">
              <RefreshCw :size="13" :class="{ spinning: featuredLoading }" aria-hidden="true" />
              <span>刷新榜单</span>
            </ElButton>
          </div>
        </div>

        <p v-if="hasSearched && searchError" class="warn-banner error" role="alert">{{ searchError }}</p>
        <p v-else-if="hasSearched && !searching && !searchResults.length" class="empty-tip">
          未找到匹配的游戏，可尝试英文原名或直接粘贴 Steam 商店链接。
        </p>
        <p v-else-if="!hasSearched && featuredError" class="warn-banner error" role="alert">
          {{ featuredError }}
          <ElButton text size="small" @click="loadFeatured(searchRegion, true)">重试</ElButton>
        </p>
        <p v-else-if="!hasSearched && featuredLoading && !activeCatalogGames.length" class="empty-tip" role="status">
          正在拉取 {{ regionLabel(searchRegion) }} 热门游戏与实时价格…
        </p>
        <p v-else-if="!hasSearched && !featuredLoading && !activeCatalogGames.length" class="empty-tip">
          当前榜单暂无可展示的游戏，可点击「刷新榜单」重试或直接搜索查价。
        </p>

        <div v-if="activeCatalogGames.length" class="price-grid">
          <article v-for="game in activeCatalogGames" :key="`${hasSearched ? 's' : featuredTab}-${game.appId}-${game.region}`" class="game-card">
            <img :src="game.headerImage" :alt="game.name" class="game-cover" loading="lazy" />
            <div class="game-body">
              <div class="game-title-row">
                <h3 class="game-name">{{ game.name }}</h3>
                <span class="appid-tag">#{{ game.appId }}</span>
              </div>

              <div class="badge-row">
                <span v-if="game.owned" class="info-badge owned">
                  已在库 · {{ formatPlaytimeHours(game.ownedPlaytimeMinutes) }}
                </span>
                <span v-if="game.watched || watchedAppIds.has(game.appId)" class="info-badge watched">
                  <Heart :size="11" aria-hidden="true" /> 已关注
                </span>
                <span v-if="game.metacriticScore" class="info-badge meta">MC {{ game.metacriticScore }}</span>
                <span v-if="game.releaseDate" class="info-badge">{{ game.releaseDate }}</span>
                <span v-for="plat in game.platforms" :key="plat" class="info-badge">{{ plat }}</span>
              </div>

              <p v-if="game.shortDescription" class="game-desc">{{ game.shortDescription }}</p>

              <div class="price-row">
                <span v-if="game.discountPercent > 0" class="discount-badge">-{{ game.discountPercent }}%</span>
                <div class="price-numbers">
                  <span v-if="game.discountPercent > 0 && game.initialFormatted" class="price-old">
                    {{ game.initialFormatted }}
                  </span>
                  <strong class="price-now">
                    {{ game.isFree ? '免费开玩' : (game.finalFormatted || '暂无定价') }}
                  </strong>
                </div>
                <span v-if="game.historyLowFormatted" class="history-low">
                  史低 {{ game.historyLowFormatted }}
                </span>
              </div>

              <div class="card-actions">
                <ElButton
                  v-if="!(game.watched || watchedAppIds.has(game.appId))"
                  size="small"
                  type="primary"
                  :loading="busyAppId === game.appId"
                  @click="openAddDialog(game)"
                >
                  <Plus :size="14" aria-hidden="true" /> 加入关注
                </ElButton>
                <ElButton size="small" @click="openCompare(game)">
                  <Globe :size="14" aria-hidden="true" /> 多区比价
                </ElButton>
                <a :href="game.storeUrl" target="_blank" rel="noopener noreferrer" class="store-link">
                  商店 <ExternalLink :size="12" aria-hidden="true" />
                </a>
              </div>
            </div>
          </article>
        </div>
      </section>

      <!-- 3. Watchlist -->
      <section class="aurora-card section-card" aria-labelledby="steam-watch-heading">
        <div class="section-head">
          <div class="title-with-stats">
            <h2 id="steam-watch-heading" class="section-title">关注清单</h2>
            <span class="watch-stat">共 {{ watchStats.total }} 款</span>
            <span v-if="watchStats.discounted" class="watch-stat accent">打折 {{ watchStats.discounted }}</span>
            <span v-if="watchStats.targetReached" class="watch-stat gold">达期望 {{ watchStats.targetReached }}</span>
          </div>
          <ElButton
            size="small"
            :loading="watchlistRefreshing"
            :disabled="!watchlist.length"
            @click="handleRefreshWatchlist"
          >
            <RefreshCw :size="14" :class="{ spinning: watchlistRefreshing }" aria-hidden="true" />
            <span>刷新全部价格</span>
          </ElButton>
        </div>

        <div class="watch-toolbar">
          <form class="quick-add-form" @submit.prevent="handleQuickAdd">
            <ElInput
              v-model="quickAddInput"
              size="small"
              clearable
              placeholder="粘贴 AppID 或商店链接快速关注…"
              :disabled="quickAdding"
            />
            <ElButton size="small" native-type="submit" type="primary" :loading="quickAdding" :disabled="!quickAddInput.trim()">
              <Plus :size="14" aria-hidden="true" /> 添加
            </ElButton>
          </form>

          <div class="filter-controls">
            <div class="tab-bar compact" role="radiogroup" aria-label="关注筛选">
              <button
                v-for="tab in [
                  { id: 'all', label: '全部' },
                  { id: 'discount', label: '打折中' },
                  { id: 'target', label: '达期望价' },
                  { id: 'unowned', label: '未入库' },
                ]"
                :key="tab.id"
                type="button"
                role="radio"
                :aria-checked="watchFilter === tab.id"
                class="pill-tab"
                :class="{ active: watchFilter === tab.id }"
                @click="watchFilter = tab.id"
              >
                {{ tab.label }}
              </button>
            </div>

            <select v-model="watchSort" class="sort-select" aria-label="排序方式">
              <option value="newest">最新添加</option>
              <option value="discount">折扣力度</option>
              <option value="price-asc">现价最低</option>
              <option value="price-desc">现价最高</option>
            </select>

            <ElInput v-model="watchKeyword" size="small" clearable placeholder="过滤关注…" class="watch-filter-input" />
          </div>
        </div>

        <div v-if="!watchlist.length" class="empty-tip">
          还没有关注任何游戏，可在上方查价结果中点击「加入关注」，或直接粘贴 AppID 添加。
        </div>
        <div v-else-if="!visibleWatchlist.length" class="empty-tip">
          当前筛选条件下没有匹配的游戏。
        </div>
        <div v-else class="watch-grid">
          <article
            v-for="item in visibleWatchlist"
            :key="item.appId"
            class="watch-card"
            :class="{ 'is-target': item.targetReached }"
          >
            <img :src="item.headerImage" :alt="item.name" class="watch-cover" loading="lazy" />
            <div class="watch-body">
              <div class="game-title-row">
                <h3 class="game-name">{{ item.name }}</h3>
                <span class="region-tag">{{ regionLabel(item.region) }}</span>
              </div>

              <div class="badge-row">
                <span v-if="item.targetReached" class="info-badge target-hit">
                  <Sparkles :size="11" aria-hidden="true" /> 已达期望价
                </span>
                <span v-if="item.atHistoryLow" class="info-badge low-hit">平史低 / 新低</span>
                <span v-if="item.owned" class="info-badge owned">
                  已在库 · {{ formatPlaytimeHours(item.ownedPlaytimeMinutes) }}
                </span>
              </div>

              <div class="price-row">
                <span v-if="item.discountPercent > 0" class="discount-badge">-{{ item.discountPercent }}%</span>
                <div class="price-numbers">
                  <span v-if="item.discountPercent > 0 && item.initialFormatted" class="price-old">
                    {{ item.initialFormatted }}
                  </span>
                  <strong class="price-now">{{ item.finalFormatted || '暂无定价' }}</strong>
                </div>
              </div>

              <div class="meta-prices">
                <span v-if="item.lowestFormatted">观测最低 {{ item.lowestFormatted }}</span>
                <span v-if="item.historyLowFormatted">史低 {{ item.historyLowFormatted }}</span>
                <span v-if="item.targetFormatted">期望 {{ item.targetFormatted }}</span>
              </div>

              <p v-if="item.note" class="watch-note">{{ item.note }}</p>

              <div class="watch-foot">
                <span v-if="item.priceUpdatedAt" class="muted-meta">
                  {{ formatDateTimeShort(item.priceUpdatedAt) }}
                </span>
                <div class="foot-actions">
                  <button type="button" class="icon-btn" title="多区比价" @click="openCompare(item)">
                    <Globe :size="14" aria-hidden="true" />
                  </button>
                  <button type="button" class="icon-btn" title="编辑关注" @click="openEditDialog(item)">
                    <Pencil :size="14" aria-hidden="true" />
                  </button>
                  <a :href="item.storeUrl" target="_blank" rel="noopener noreferrer" class="icon-btn" title="Steam 商店">
                    <ExternalLink :size="14" aria-hidden="true" />
                  </a>
                  <button
                    type="button"
                    class="icon-btn danger"
                    title="移除关注"
                    :disabled="busyAppId === item.appId"
                    @click="handleRemoveWatch(item)"
                  >
                    <Trash2 :size="14" aria-hidden="true" />
                  </button>
                </div>
              </div>
            </div>
          </article>
        </div>
      </section>
    </div>

    <!-- Multi-Region Price Compare Dialog -->
    <ElDialog
      v-model="compareOpen"
      :title="compareTarget ? `多区比价 · ${compareTarget.name}` : '多区比价'"
      width="min(520px, calc(100vw - 32px))"
    >
      <div v-if="compareTarget" class="compare-list">
        <div v-for="row in compareRows" :key="row.region" class="compare-row">
          <div class="compare-region">
            <strong>{{ regionLabel(row.region) }}</strong>
            <code>{{ row.region }}</code>
          </div>
          <div class="compare-price">
            <span v-if="row.status === 'loading'" class="muted-meta">查询中…</span>
            <span v-else-if="row.status === 'error'" class="error-text">{{ row.error }}</span>
            <template v-else-if="row.data">
              <span v-if="row.data.discountPercent > 0" class="discount-badge">-{{ row.data.discountPercent }}%</span>
              <span v-if="row.data.discountPercent > 0 && row.data.initialFormatted" class="price-old">
                {{ row.data.initialFormatted }}
              </span>
              <strong>{{ row.data.isFree ? '免费开玩' : (row.data.finalFormatted || '未发售/无定价') }}</strong>
              <span v-if="row.data.historyLowFormatted" class="history-low">史低 {{ row.data.historyLowFormatted }}</span>
            </template>
          </div>
        </div>
      </div>
      <template #footer>
        <ElButton @click="compareOpen = false">关闭</ElButton>
      </template>
    </ElDialog>

    <!-- Add / Edit Watchlist Dialog -->
    <ElDialog
      v-model="editOpen"
      :title="editMode === 'add' ? '加入关注清单' : '编辑关注信息'"
      width="min(440px, calc(100vw - 32px))"
      :close-on-click-modal="!editSaving"
    >
      <form class="edit-form" @submit.prevent="saveWatchDialog">
        <p class="edit-game-name">{{ editForm.name }} <code>#{{ editForm.appId }}</code></p>
        <label>
          关注区服
          <select v-model="editForm.region" class="sort-select full" :disabled="editSaving">
            <option v-for="region in STEAM_REGIONS" :key="region.code" :value="region.code">
              {{ region.label }}（{{ region.code }} · {{ region.currency }}）
            </option>
          </select>
        </label>
        <label>
          期望入手价（{{ regionSymbol(editForm.region) }}，留空不设）
          <ElInput v-model="editForm.targetAmount" placeholder="例如：149 或 99.5" :disabled="editSaving" />
        </label>
        <label>
          备注（可选）
          <ElInput v-model="editForm.note" maxlength="240" placeholder="例如：等夏促或联机时入手" :disabled="editSaving" />
        </label>
      </form>
      <template #footer>
        <ElButton :disabled="editSaving" @click="editOpen = false">取消</ElButton>
        <ElButton type="primary" :loading="editSaving" @click="saveWatchDialog">
          {{ editMode === 'add' ? '加入关注' : '保存' }}
        </ElButton>
      </template>
    </ElDialog>
  </section>
</template>

<style scoped>
.steam-page {
  padding-block: 14px 64px;
  display: grid;
  gap: 20px;
}

.state-card,
.lock-card {
  max-width: 440px;
  margin: 48px auto;
  padding: 36px 28px;
  text-align: center;
  display: grid;
  justify-items: center;
  gap: 14px;
}

.lock-icon {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  border-radius: 16px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.lock-card h1 { font-size: 22px; margin: 0; }
.lock-desc { color: var(--color-muted); font-size: 13.5px; line-height: 1.6; }
.lock-form { width: 100%; display: flex; gap: 8px; }
.lock-form .el-input { flex: 1; }
.lock-error { color: var(--el-color-danger); font-size: 13px; }

.steam-content { display: grid; gap: 20px; }

.page-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}

.page-title {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: clamp(24px, 3vw, 30px);
  margin: 0;
}

.page-title svg { color: var(--color-accent); }
.page-sub { color: var(--color-muted); font-size: 13.5px; margin-top: 4px; }

.ghost-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  font-size: 12.5px;
  font-weight: 600;
  color: var(--color-text);
  background: color-mix(in srgb, var(--color-surface) 80%, transparent);
}
.ghost-link:hover { border-color: var(--color-accent); color: var(--color-accent); }

.section-card {
  padding: clamp(16px, 2.5vw, 24px);
  display: grid;
  gap: 16px;
}

.section-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 14px;
}

.section-title { font-size: 17px; font-weight: 750; margin: 0; }
.section-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.muted-meta { color: var(--color-muted); font-size: 12px; }

.empty-inline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  background: color-mix(in srgb, var(--color-bg) 70%, transparent);
  color: var(--color-muted);
  font-size: 13px;
}

.warn-banner {
  padding: 10px 14px;
  border-radius: 10px;
  border: 1px solid color-mix(in srgb, var(--aurora-gold) 45%, var(--color-border));
  background: color-mix(in srgb, var(--aurora-gold) 12%, transparent);
  font-size: 13px;
}
.warn-banner.error {
  border-color: color-mix(in srgb, var(--el-color-danger) 40%, var(--color-border));
  background: color-mix(in srgb, var(--el-color-danger) 8%, transparent);
  color: var(--el-color-danger);
}

.profile-row { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
.profile-avatar {
  width: 64px;
  height: 64px;
  border-radius: 16px;
  object-fit: cover;
  border: 1px solid var(--color-border);
}
.profile-info { display: grid; gap: 6px; min-width: 0; }
.profile-name-line { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.profile-name { font-size: 19px; font-weight: 750; }
.level-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 12px;
  font-weight: 700;
}
.state-badge {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  background: color-mix(in srgb, var(--color-border) 50%, transparent);
  color: var(--color-muted);
}
.state-badge.state-on {
  background: color-mix(in srgb, var(--color-accent) 16%, transparent);
  color: var(--color-accent);
}
.state-badge.state-game {
  background: color-mix(in srgb, #22c55e 18%, transparent);
  color: #16a34a;
}
.profile-meta { display: flex; align-items: center; gap: 12px; font-size: 12.5px; color: var(--color-muted); flex-wrap: wrap; }
.ext-link, .store-link { display: inline-flex; align-items: center; gap: 3px; color: var(--color-accent); font-size: 12.5px; font-weight: 600; }

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.stat-box {
  padding: 14px 16px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
  background: color-mix(in srgb, var(--color-surface) 70%, var(--color-bg));
  display: grid;
  gap: 4px;
}
.stat-box span { font-size: 12px; color: var(--color-muted); }
.stat-box strong { font-size: 22px; font-weight: 800; font-variant-numeric: tabular-nums; }
.stat-box small { font-size: 12px; font-weight: 600; color: var(--color-muted); }

.games-shelf { display: grid; gap: 12px; }
.tab-bar { display: flex; flex-wrap: wrap; gap: 6px; }
.pill-tab, .region-pill {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: transparent;
  color: var(--color-muted);
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
  transition: background-color 0.18s ease, color 0.18s ease, border-color 0.18s ease;
}
.pill-tab:hover, .region-pill:hover { border-color: var(--color-accent); color: var(--color-accent); }
.pill-tab.active, .region-pill.active {
  border-color: transparent;
  background: var(--pill-highlight-bg);
  color: var(--pill-highlight-text);
  box-shadow: var(--pill-highlight-glow);
}

.region-pills { display: flex; flex-wrap: wrap; gap: 6px; }

.account-games-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.mini-game-card {
  border: 1px solid var(--color-border);
  border-radius: 12px;
  overflow: hidden;
  background: color-mix(in srgb, var(--color-surface) 88%, transparent);
  display: grid;
}
.mini-cover { width: 100%; aspect-ratio: 460 / 215; object-fit: cover; display: block; background: var(--color-image-placeholder); }
.mini-body { padding: 10px 12px; display: grid; gap: 6px; }
.mini-name { font-size: 13.5px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; margin: 0; }
.mini-time { display: flex; align-items: center; gap: 4px; font-size: 11.5px; color: var(--color-muted); flex-wrap: wrap; }
.mini-actions { display: flex; align-items: center; gap: 6px; margin-top: 2px; }
.mini-btn {
  padding: 3px 9px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: transparent;
  color: var(--color-text);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
}
.mini-btn:hover { border-color: var(--color-accent); color: var(--color-accent); }
.watched-chip { font-size: 11.5px; color: var(--color-accent); font-weight: 600; }

.search-bar { display: flex; gap: 10px; }
.search-bar .el-input { flex: 1; }
.catalog-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 12px;
}
.back-featured-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: transparent;
  color: var(--color-accent);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.back-featured-btn:hover { background: var(--color-accent-soft); border-color: var(--color-accent); }
.empty-tip { color: var(--color-muted); font-size: 13.5px; padding: 16px 0 6px; }

.price-grid,
.watch-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.game-card,
.watch-card {
  display: grid;
  grid-template-columns: 190px minmax(0, 1fr);
  border: 1px solid var(--color-border);
  border-radius: 14px;
  overflow: hidden;
  background: color-mix(in srgb, var(--color-surface) 90%, transparent);
}
.watch-card.is-target {
  border-color: color-mix(in srgb, var(--aurora-gold) 70%, var(--color-accent));
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--aurora-gold) 30%, transparent);
}

.game-cover,
.watch-cover {
  width: 100%;
  height: 100%;
  min-height: 120px;
  object-fit: cover;
  background: var(--color-image-placeholder);
  display: block;
}

.game-body,
.watch-body {
  padding: 12px 14px;
  display: grid;
  gap: 8px;
  align-content: space-between;
  min-width: 0;
}

.game-title-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; }
.game-name { font-size: 15px; font-weight: 750; line-height: 1.35; margin: 0; overflow-wrap: anywhere; }
.appid-tag, .region-tag {
  flex-shrink: 0;
  padding: 2px 7px;
  border-radius: 6px;
  background: color-mix(in srgb, var(--color-border) 45%, transparent);
  color: var(--color-muted);
  font-size: 11px;
  font-family: var(--font-code);
}

.badge-row { display: flex; flex-wrap: wrap; gap: 5px; }
.info-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 2px 7px;
  border-radius: 6px;
  background: color-mix(in srgb, var(--color-bg) 75%, var(--color-border));
  color: var(--color-muted);
  font-size: 11px;
  font-weight: 600;
}
.info-badge.owned { background: color-mix(in srgb, var(--color-accent) 14%, transparent); color: var(--color-accent); }
.info-badge.watched { background: color-mix(in srgb, #e11d48 12%, transparent); color: #e11d48; }
.info-badge.target-hit { background: color-mix(in srgb, var(--aurora-gold) 24%, transparent); color: #b45309; }
.info-badge.low-hit { background: color-mix(in srgb, #16a34a 18%, transparent); color: #15803d; }

.game-desc {
  font-size: 12px;
  color: var(--color-muted);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.price-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.discount-badge {
  padding: 2px 7px;
  border-radius: 6px;
  background: #4c6b22;
  color: #beee11;
  font-size: 12.5px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.price-numbers { display: flex; align-items: baseline; gap: 6px; }
.price-old { text-decoration: line-through; color: var(--color-muted); font-size: 12px; font-variant-numeric: tabular-nums; }
.price-now { font-size: 16.5px; font-weight: 800; font-variant-numeric: tabular-nums; }
.history-low { font-size: 11.5px; color: var(--color-muted); }

.meta-prices { display: flex; flex-wrap: wrap; gap: 8px 12px; font-size: 12px; color: var(--color-muted); font-variant-numeric: tabular-nums; }
.watch-note { font-size: 12px; color: var(--color-text); opacity: 0.85; overflow-wrap: anywhere; }

.card-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.card-actions .el-button { margin: 0; }

.title-with-stats { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.watch-stat {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 650;
  background: color-mix(in srgb, var(--color-border) 45%, transparent);
  color: var(--color-muted);
}
.watch-stat.accent { background: color-mix(in srgb, #16a34a 18%, transparent); color: #15803d; }
.watch-stat.gold { background: color-mix(in srgb, var(--aurora-gold) 24%, transparent); color: #b45309; }

.watch-toolbar { display: grid; gap: 10px; }
.quick-add-form { display: flex; gap: 8px; max-width: 440px; }
.quick-add-form .el-input { flex: 1; }
.filter-controls { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 10px; }
.sort-select {
  height: 30px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 12.5px;
}
.sort-select.full { width: 100%; height: 34px; }
.watch-filter-input { width: 170px; }

.watch-foot { display: flex; align-items: center; justify-content: space-between; gap: 8px; border-top: 1px dashed var(--color-border); padding-top: 8px; }
.foot-actions { display: flex; align-items: center; gap: 4px; }
.icon-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
}
.icon-btn:hover { background: var(--color-accent-soft); color: var(--color-accent); }
.icon-btn.danger:hover { background: color-mix(in srgb, var(--el-color-danger) 12%, transparent); color: var(--el-color-danger); }

.compare-list { display: grid; gap: 10px; }
.compare-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid var(--color-border);
}
.compare-region { display: flex; align-items: center; gap: 8px; }
.compare-region code { color: var(--color-muted); font-size: 11.5px; }
.compare-price { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; justify-content: flex-end; }
.error-text { color: var(--el-color-danger); font-size: 12.5px; }

.edit-form { display: grid; gap: 14px; }
.edit-game-name { font-weight: 700; margin: 0; }
.edit-game-name code { color: var(--color-muted); font-weight: 400; font-size: 12px; margin-left: 6px; }
.edit-form label { display: grid; gap: 6px; font-size: 13px; font-weight: 600; }

.spinning { animation: spin 0.9s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

@media (max-width: 1080px) {
  .account-games-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .price-grid, .watch-grid { grid-template-columns: 1fr; }
}

@media (max-width: 720px) {
  .stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .game-card, .watch-card { grid-template-columns: 1fr; }
  .game-cover, .watch-cover { aspect-ratio: 460 / 215; min-height: 0; }
  .search-bar { flex-direction: column; }
  .quick-add-form { max-width: none; }
  .watch-filter-input { width: 100%; }
}
</style>
