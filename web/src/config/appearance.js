export const SITE_BRAND_NAME = '栖光'
export const SITE_BRAND_SUBTITLE = '个人数字花园'

export const appearanceThemes = [
  {
    id: 'paper',
    name: '山海栖光',
    swatches: ['#1d6b52', '#e4b973'],
    darkSwatches: ['#a9ecc9', '#f0c070'],
  },
  {
    id: 'christmas',
    name: '冬日圣诞',
    festive: true,
    swatches: ['#1c523b', '#c43c39'],
    darkSwatches: ['#f2c46d', '#df554f'],
  },
  {
    id: 'manual',
    name: '极客星轨',
    swatches: ['#1f57a4', '#0e94b8'],
    darkSwatches: ['#8cc2ff', '#45d1e6'],
  },
  {
    id: 'magazine',
    name: '琥珀画报',
    swatches: ['#9c412d', '#d4884a'],
    darkSwatches: ['#f2b279', '#e57a5c'],
  },
]

export const appearanceFonts = [
  { id: 'rounded', name: '圆润字体', sample: 'Aa' },
  { id: 'sans', name: '清晰黑体', sample: 'Aa' },
  { id: 'serif', name: '衬线字体', sample: 'Aa' },
]

export const colorModes = [
  { id: 'dark', name: '深色' },
  { id: 'light', name: '浅色' },
]

export const defaultAppearance = {
  theme: 'paper',
  font: 'sans',
  colorMode: 'dark',
}
