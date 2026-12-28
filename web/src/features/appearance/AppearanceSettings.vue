<script setup>
import { computed, ref } from 'vue'
import { Moon, Mountain, Orbit, SlidersHorizontal, Snowflake, Sun } from '@lucide/vue'
import { ElPopover } from 'element-plus'
import { appearanceFonts, appearanceThemes, colorModes } from '../../config/appearance'
import { appearance } from '../../composables/useAppearance'

defineProps({
  compact: {
    type: Boolean,
    default: false,
  },
})

const isOpen = ref(false)
const isDark = computed(() => appearance.colorMode === 'dark')
const isFestive = computed(() => appearance.theme === 'christmas')

const themeIcons = {
  paper: Mountain,
  christmas: Snowflake,
  manual: Orbit,
  magazine: Sun,
}

const activeThemeIcon = computed(() => themeIcons[appearance.theme] ?? SlidersHorizontal)

function themeSwatches(option) {
  return isDark.value ? option.darkSwatches : option.swatches
}
</script>

<template>
  <ElPopover
    v-model:visible="isOpen"
    :width="316"
    placement="bottom-end"
    trigger="click"
    :teleported="false"
    :show-arrow="false"
    popper-class="appearance-popover modern-appearance-popover"
  >
    <template #reference>
      <button
        type="button"
        class="appearance-pill-btn"
        :class="{ 'is-compact': compact, 'is-open': isOpen, 'is-festive': isFestive }"
        :aria-expanded="isOpen"
        aria-label="显示设置"
      >
        <component
          :is="activeThemeIcon"
          :size="15"
          :class="{ 'festive-spin': isFestive }"
          aria-hidden="true"
        />
        <span class="trigger-label">显示设置</span>
        <span class="live-swatch" aria-hidden="true" />
      </button>
    </template>

    <div class="studio-appearance-panel">
      <!-- 1. Theme Swatch Cards (2x2) -->
      <section class="panel-group" aria-label="页面风格">
        <div class="group-label">风格</div>
        <div class="swatch-grid" role="radiogroup" aria-label="页面风格">
          <button
            v-for="option in appearanceThemes"
            :key="option.id"
            type="button"
            role="radio"
            :aria-checked="appearance.theme === option.id"
            class="swatch-card"
            :class="{ 'is-active': appearance.theme === option.id, 'is-christmas': option.festive }"
            @click="appearance.theme = option.id"
          >
            <span class="swatch-dots" aria-hidden="true">
              <i :style="{ background: themeSwatches(option)[0] }" />
              <i :style="{ background: themeSwatches(option)[1] }" />
            </span>
            <span class="swatch-name">{{ option.name }}</span>
            <component :is="themeIcons[option.id]" :size="13" class="swatch-badge" aria-hidden="true" />
          </button>
        </div>
      </section>

      <!-- 2. Color Mode -->
      <section class="panel-group" aria-label="色调">
        <div class="group-label">色调</div>
        <div class="segmented-track" role="radiogroup" aria-label="色调">
          <button
            v-for="mode in colorModes"
            :key="mode.id"
            type="button"
            role="radio"
            :aria-checked="appearance.colorMode === mode.id"
            class="seg-btn"
            :class="{ 'is-active': appearance.colorMode === mode.id }"
            @click="appearance.colorMode = mode.id"
          >
            <Sun v-if="mode.id === 'light'" :size="13" aria-hidden="true" />
            <Moon v-else :size="13" aria-hidden="true" />
            <span>{{ mode.name }}</span>
          </button>
        </div>
      </section>

      <!-- 3. Font Direct Touch Chips -->
      <section class="panel-group" aria-label="字体">
        <div class="group-label">字体</div>
        <div class="font-grid" role="radiogroup" aria-label="字体">
          <button
            v-for="font in appearanceFonts"
            :key="font.id"
            type="button"
            role="radio"
            :aria-checked="appearance.font === font.id"
            class="font-chip"
            :class="[`font-chip--${font.id}`, { 'is-active': appearance.font === font.id }]"
            @click="appearance.font = font.id"
          >
            <span class="font-glyph">{{ font.sample }}</span>
            <span class="font-title">{{ font.name.slice(0, 2) }}</span>
          </button>
        </div>
      </section>
    </div>
  </ElPopover>
</template>

<style scoped>
.appearance-pill-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 36px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: color-mix(in srgb, var(--color-surface) 88%, transparent);
  color: var(--color-text);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.22s ease, background-color 0.22s ease, box-shadow 0.22s ease;
}

.appearance-pill-btn:hover,
.appearance-pill-btn.is-open {
  border-color: var(--color-accent);
  box-shadow: 0 4px 14px -4px var(--spotlight-glow);
}

.appearance-pill-btn.is-compact {
  height: 36px;
  padding: 0 13px;
  border: 1px solid color-mix(in srgb, var(--color-accent) 26%, var(--color-border));
  background: color-mix(in srgb, var(--color-accent-soft) 72%, transparent);
}

.appearance-pill-btn.is-compact:hover,
.appearance-pill-btn.is-compact.is-open {
  border-color: color-mix(in srgb, var(--aurora-gold) 52%, var(--color-accent));
  background: var(--color-accent-soft);
}

.appearance-pill-btn.is-festive {
  color: var(--color-accent);
}

.festive-spin {
  color: var(--accent-secondary);
}

.live-swatch {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #5ce6a0;
  box-shadow: 0 0 8px rgb(92 230 160 / 85%);
}

.studio-appearance-panel {
  display: grid;
  gap: 14px;
  padding: 2px;
}

.panel-group {
  display: grid;
  gap: 7px;
}

.group-label {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--color-muted);
}

.swatch-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.swatch-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 11px;
  border: 1px solid var(--color-border);
  border-radius: 11px;
  background: color-mix(in srgb, var(--color-bg) 55%, var(--color-surface));
  color: var(--color-text);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.2s ease, background-color 0.2s ease, box-shadow 0.2s ease;
}

.swatch-card:hover {
  border-color: color-mix(in srgb, var(--color-accent) 55%, var(--color-border));
}

.swatch-card.is-active {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--color-accent) 28%, transparent);
}

.swatch-dots {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}

.swatch-dots i {
  display: block;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  box-shadow: 0 0 0 1.5px var(--color-surface);
}

.swatch-dots i + i {
  margin-left: -4px;
}

.swatch-name {
  white-space: nowrap;
}

.swatch-badge {
  margin-left: auto;
  color: var(--accent-secondary);
  opacity: 0.9;
}

.segmented-track {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: 1fr;
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--color-bg) 82%, var(--color-border));
}

.seg-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 30px;
  padding: 0 10px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--color-muted);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.2s ease, color 0.2s ease, box-shadow 0.2s ease;
}

.seg-btn:hover {
  color: var(--color-text);
}

.seg-btn.is-active {
  background: var(--color-surface);
  color: var(--color-accent);
  box-shadow: 0 2px 7px rgb(0 0 0 / 8%);
}

.font-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 7px;
}

.font-chip {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 7px 6px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: color-mix(in srgb, var(--color-bg) 50%, var(--color-surface));
  color: var(--color-muted);
  cursor: pointer;
  transition: border-color 0.2s ease, background-color 0.2s ease, color 0.2s ease;
}

.font-chip--rounded .font-glyph { font-family: var(--font-ui-rounded); }
.font-chip--sans .font-glyph { font-family: var(--font-ui-sans); }
.font-chip--serif .font-glyph { font-family: var(--font-ui-serif); }

.font-glyph {
  font-size: 16px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--color-text);
}

.font-title {
  font-size: 11px;
  font-weight: 600;
}

.font-chip:hover {
  border-color: color-mix(in srgb, var(--color-accent) 48%, var(--color-border));
}

.font-chip.is-active {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.font-chip.is-active .font-glyph {
  color: var(--color-accent);
}

@media (max-width: 600px) {
  .appearance-pill-btn.is-compact {
    height: 30px;
    padding: 0 8px;
  }
  .appearance-pill-btn.is-compact .trigger-label,
  .appearance-pill-btn.is-compact .live-swatch {
    display: none;
  }
}
</style>
