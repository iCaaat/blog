import { reactive, watch } from 'vue'
import { appearanceFonts, appearanceThemes, colorModes, defaultAppearance } from '../config/appearance'

const storageKey = 'blog-appearance'
const legacyThemeKey = 'blog-theme'
const themeIds = new Set(appearanceThemes.map(({ id }) => id))
const fontIds = new Set(appearanceFonts.map(({ id }) => id))
const colorModeIds = new Set(colorModes.map(({ id }) => id))

function readAppearance() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) ?? '{}')
    const legacyTheme = localStorage.getItem(legacyThemeKey)

    return {
      theme: themeIds.has(saved.theme)
        ? saved.theme
        : themeIds.has(legacyTheme)
          ? legacyTheme
          : defaultAppearance.theme,
      font: fontIds.has(saved.font) ? saved.font : defaultAppearance.font,
      colorMode: colorModeIds.has(saved.colorMode) ? saved.colorMode : defaultAppearance.colorMode,
    }
  } catch {
    return { ...defaultAppearance }
  }
}

function applyAppearance(settings) {
  const root = document.documentElement
  root.dataset.theme = settings.theme
  root.dataset.colorMode = settings.colorMode
  root.dataset.font = settings.font
  root.classList.toggle('dark', settings.colorMode === 'dark')
  root.style.colorScheme = settings.colorMode
}

function saveAppearance(settings) {
  applyAppearance(settings)
  try {
    localStorage.setItem(storageKey, JSON.stringify(settings))
  } catch {
    // The current-page settings still work when browser storage is unavailable.
  }
}

export const appearance = reactive(readAppearance())

watch(appearance, saveAppearance, { deep: true, immediate: true })
