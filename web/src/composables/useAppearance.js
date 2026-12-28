import { reactive, watch } from 'vue'
import {
  appearanceFonts,
  appearanceThemes,
  colorModes,
  defaultAppearance,
  SITE_BRAND_NAME,
} from '../config/appearance'

const storageKey = 'blog-appearance'
const schemaVersion = 3
const themeIds = new Set(appearanceThemes.map(({ id }) => id))
const fontIds = new Set(appearanceFonts.map(({ id }) => id))
const colorModeIds = new Set(colorModes.map(({ id }) => id))

function readAppearance() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) ?? '{}')
    if (saved.v !== schemaVersion) {
      return { ...defaultAppearance }
    }

    return {
      theme: themeIds.has(saved.theme) ? saved.theme : defaultAppearance.theme,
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
    localStorage.setItem(storageKey, JSON.stringify({ ...settings, v: schemaVersion }))
  } catch {
    // The current-page settings still work when browser storage is unavailable.
  }
}

export const appearance = reactive(readAppearance())

export function currentBrandName() {
  return SITE_BRAND_NAME
}

watch(appearance, saveAppearance, { deep: true, immediate: true })
