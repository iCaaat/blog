<script setup>
import { computed, ref } from 'vue'
import { ArrowRight, KeyRound, LayoutGrid, Lock, Search, X } from '@lucide/vue'
import { RouterLink } from 'vue-router'
import { moduleGroups } from '../../config/navigation'
import { handleSpotlightMove } from '../../composables/useSpotlight'

const activeSection = ref('all')
const query = ref('')

const accessMeta = {
  diary: { type: 'key', label: '口令' },
  health: { type: 'key', label: '口令' },
  todo: { type: 'key', label: '口令' },
  steam: { type: 'key', label: '口令' },
  learning: { type: 'lock', label: '登录' },
  files: { type: 'lock', label: '登录' },
}

const totalCount = computed(() =>
  moduleGroups.reduce((sum, group) => sum + group.entries.length, 0),
)

const sectionTabs = computed(() => [
  { id: 'all', title: '全部板块', count: totalCount.value },
  ...moduleGroups.map((group) => ({
    id: group.title,
    title: group.title,
    count: group.entries.length,
  })),
])

const renderedSections = computed(() => {
  const q = query.value.trim().toLowerCase()

  return moduleGroups
    .filter((group) => activeSection.value === 'all' || activeSection.value === group.title)
    .map((group, groupIndex) => {
      const entries = group.entries
        .filter((entry) => {
          if (!q) return true
          return (
            (entry.name ?? '').toLowerCase().includes(q) ||
            (entry.description ?? '').toLowerCase().includes(q) ||
            group.title.toLowerCase().includes(q)
          )
        })
        .map((entry) => ({
          ...entry,
          access: entry.access ? accessMeta[entry.access] : (accessMeta[entry.id] ?? null),
        }))

      return {
        title: group.title,
        index: String(groupIndex + 1).padStart(2, '0'),
        entries,
      }
    })
    .filter((section) => section.entries.length > 0)
})
</script>

<template>
  <div class="modern-hub" @pointermove="handleSpotlightMove">
    <!-- 1. Section Filter & Quick Search Bar -->
    <div class="hub-toolbar">
      <div class="section-pills" role="radiogroup" aria-label="板块筛选">
        <button
          v-for="tab in sectionTabs"
          :key="tab.id"
          type="button"
          role="radio"
          :aria-checked="activeSection === tab.id"
          class="sec-pill"
          :class="{ 'is-active': activeSection === tab.id }"
          @click="activeSection = tab.id"
        >
          <span>{{ tab.title }}</span>
          <i class="sec-count">{{ tab.count }}</i>
        </button>
      </div>

      <div class="hub-search" :class="{ 'has-value': Boolean(query) }">
        <Search :size="14" class="search-icon" aria-hidden="true" />
        <input
          v-model="query"
          type="search"
          class="hub-search-input"
          placeholder="查找模块..."
          aria-label="查找导航模块"
        />
        <button
          v-if="query"
          type="button"
          class="clear-btn"
          aria-label="清空搜索"
          @click="query = ''"
        >
          <X :size="12" aria-hidden="true" />
        </button>
      </div>
    </div>

    <!-- 2. Empty Search State -->
    <div v-if="!renderedSections.length" class="hub-empty">
      <p>未找到匹配的板块或页面</p>
      <button type="button" class="reset-btn" @click="query = ''; activeSection = 'all'">显示全部</button>
    </div>

    <!-- 3. Partitioned Sections -->
    <div v-else class="sections-stack">
      <section
        v-for="section in renderedSections"
        :key="section.title"
        class="hub-section"
        :aria-labelledby="`sec-${section.title}`"
      >
        <header class="section-header">
          <span class="section-bar" aria-hidden="true" />
          <h2 :id="`sec-${section.title}`" class="section-title">{{ section.title }}</h2>
          <span class="section-badge">{{ section.entries.length }}</span>
          <span class="section-rule" aria-hidden="true" />
        </header>

        <div class="section-cards-grid">
          <component
            :is="entry.to ? RouterLink : 'article'"
            v-for="entry in section.entries"
            :key="entry.id"
            :to="entry.to"
            class="aurora-card module-tile"
            :class="{
              'is-available': Boolean(entry.to),
              'is-planned': !entry.to,
            }"
          >
            <div class="module-tile-top">
              <span class="module-icon-well" aria-hidden="true">
                <component :is="entry.icon ?? LayoutGrid" :size="20" :stroke-width="1.8" />
              </span>

              <div class="module-badges">
                <span v-if="entry.access?.type === 'key'" class="access-tag">
                  <KeyRound :size="11" aria-hidden="true" />
                  <span>{{ entry.access.label }}</span>
                </span>
                <span v-else-if="entry.access?.type === 'lock'" class="access-tag">
                  <Lock :size="11" aria-hidden="true" />
                  <span>{{ entry.access.label }}</span>
                </span>

                <span v-if="!entry.to" class="planned-tag">规划中</span>
                <span v-else class="go-indicator" aria-hidden="true">
                  <ArrowRight :size="15" />
                </span>
              </div>
            </div>

            <div class="module-tile-body">
              <h3 class="module-name">{{ entry.name }}</h3>
              <p v-if="entry.description" class="module-desc">{{ entry.description }}</p>
            </div>
          </component>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.modern-hub {
  padding-block: 12px 60px;
}

.hub-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 28px;
}

.section-pills {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
}

.sec-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: color-mix(in srgb, var(--color-surface) 85%, transparent);
  color: var(--color-muted);
  font-size: 13px;
  font-weight: 650;
  cursor: pointer;
  transition: background-color 0.2s ease, color 0.2s ease, border-color 0.2s ease;
}

.sec-pill:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.sec-pill.is-active {
  border-color: transparent;
  background: var(--pill-highlight-bg);
  color: var(--pill-highlight-text);
  box-shadow: var(--pill-highlight-glow);
}

.sec-count {
  font-style: normal;
  font-size: 11px;
  opacity: 0.76;
  font-variant-numeric: tabular-nums;
}

.hub-search {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 34px;
  padding: 0 10px 0 12px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.hub-search:focus-within,
.hub-search.has-value {
  border-color: var(--color-accent);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--color-accent) 12%, transparent);
}

.search-icon {
  color: var(--color-muted);
  flex-shrink: 0;
}

.hub-search-input {
  width: 150px;
  border: none;
  outline: none;
  background: transparent;
  color: var(--color-text);
  font-size: 13px;
}

.hub-search-input::-webkit-search-cancel-button {
  display: none;
}

.clear-btn {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 50%;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  cursor: pointer;
}

.hub-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  min-height: 200px;
  border-radius: var(--bento-radius);
  border: 1px dashed var(--color-border);
  color: var(--color-muted);
  font-size: 13.5px;
}

.reset-btn {
  height: 32px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}

.reset-btn:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.sections-stack {
  display: grid;
  gap: 34px;
}

.hub-section {
  display: grid;
  gap: 15px;
}

.section-header {
  display: flex;
  align-items: center;
  gap: 10px;
}

.section-bar {
  width: 4px;
  height: 16px;
  border-radius: 999px;
  background: linear-gradient(180deg, var(--color-accent), var(--accent-secondary));
}

.section-title {
  font-size: 16px;
  font-weight: 750;
  letter-spacing: 0.04em;
}

.section-badge {
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 11.5px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.section-rule {
  flex: 1;
  height: 1px;
  margin-left: 6px;
  background: linear-gradient(
    90deg,
    var(--color-border),
    color-mix(in srgb, var(--color-border) 25%, transparent)
  );
}

.section-cards-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.module-tile {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 16px;
  min-height: 146px;
  padding: 18px 20px;
}

.module-tile.is-planned {
  border: 1px dashed var(--color-border);
  background: color-mix(in srgb, var(--color-surface) 62%, var(--color-bg));
}

.module-tile-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.module-icon-well {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: var(--card-well-bg);
  border: 1px solid color-mix(in srgb, var(--color-accent) 18%, var(--color-border));
  color: var(--color-accent);
  box-shadow: inset 0 1px 0 color-mix(in srgb, white 50%, transparent);
  transition: background 0.24s ease, color 0.24s ease, border-color 0.24s ease;
}

.module-tile.is-available:hover .module-icon-well {
  background: var(--color-accent);
  border-color: var(--color-accent);
  color: var(--color-on-accent);
}

.module-badges {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.access-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border-radius: 7px;
  background: color-mix(in srgb, var(--color-bg) 78%, var(--color-border));
  color: var(--color-muted);
  font-size: 11px;
  font-weight: 650;
}

.planned-tag {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  border: 1px dashed var(--color-border);
  color: var(--color-muted);
  font-size: 11px;
  font-weight: 600;
}

.go-indicator {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 8px;
  color: var(--color-muted);
  opacity: 0.55;
  transition: opacity 0.2s ease, color 0.2s ease, background-color 0.2s ease;
}

.module-tile.is-available:hover .go-indicator {
  opacity: 1;
  color: var(--color-accent);
  background: var(--color-accent-soft);
}

.module-tile-body {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 4px;
}

.module-name {
  font-size: 16.5px;
  font-weight: 700;
  line-height: 1.35;
}

.module-desc {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.58;
  color: var(--color-muted);
}

@media (max-width: 920px) {
  .section-cards-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 600px) {
  .hub-search { width: 100%; }
  .hub-search-input { width: 100%; }
  .section-cards-grid { grid-template-columns: 1fr; gap: 12px; }
  .module-tile { min-height: 124px; padding: 15px 16px; gap: 12px; }
}
</style>
