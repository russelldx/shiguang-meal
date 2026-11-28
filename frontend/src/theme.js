import { reactive } from 'vue'
import { BASE_URL } from '@/config'

export const PRESETS = [
  { id: 'warm', name: '暖阳', primary: '#A9542F', accent: '#B8894B', bg: '#F7F4EE' },
  { id: 'matcha', name: '抹茶', primary: '#5B8C5A', accent: '#C9D96B', bg: '#F5F8EF' },
  { id: 'ocean', name: '海盐', primary: '#3C7A89', accent: '#8FBFBF', bg: '#F1F7F7' },
  { id: 'grape', name: '葡萄', primary: '#7A5AA6', accent: '#E0A6C8', bg: '#F7F3FA' },
  { id: 'ink', name: '墨夜', primary: '#D8A94A', accent: '#B08968', bg: '#211E1B' }
]

export const STYLES = [
  { id: 'soft', name: '温润', desc: '细边框，很小圆角' },
  { id: 'minimal', name: '素净', desc: '直角，无阴影' },
  { id: 'bold', name: '鲜明', desc: '略重的分割线与阴影' }
]

export const COLOR_SWATCHES = [
  '#E8663C', '#D94F4F', '#E0913C', '#C9A227', '#5B8C5A', '#3C8C7A',
  '#3C7A89', '#4F6BD9', '#7A5AA6', '#B05A8C', '#6B6259', '#2F2A26'
]

const THEME_KEY = 'sg_theme'

export const themeState = reactive({
  preset: 'warm',
  style: 'soft',
  primaryColor: '#A9542F',
  accentColor: '#B8894B',
  backgroundUrl: ''
})

function presetOf(id) {
  return PRESETS.find((p) => p.id === id) || PRESETS[0]
}

export function isDark() {
  return themeState.preset === 'ink'
}

export function themeVars() {
  const preset = presetOf(themeState.preset)
  const bg = themeState.preset === 'ink' ? preset.bg : preset.bg
  const dark = isDark()
  const radius = themeState.style === 'minimal' ? '0rpx'
    : themeState.style === 'bold' ? '14rpx' : '6rpx'
  const shadow = themeState.style === 'bold'
    ? '0 6rpx 18rpx rgba(60, 44, 28, 0.08)'
    : 'none'
  return {
    '--primary': themeState.primaryColor,
    '--accent': themeState.accentColor,
    '--bg': bg,
    '--card': dark ? 'rgba(44, 40, 36, 0.94)' : '#FFFDF9',
    '--card-solid': dark ? '#2C2824' : '#FFFDF9',
    '--text': dark ? '#F3EDE3' : '#2B2622',
    '--muted': dark ? 'rgba(243, 237, 227, 0.6)' : '#8A8177',
    '--line': dark ? 'rgba(243, 237, 227, 0.16)' : 'rgba(60, 44, 28, 0.14)',
    '--primary-soft': hexToRgba(themeState.primaryColor, dark ? 0.22 : 0.08),
    '--accent-soft': hexToRgba(themeState.accentColor, dark ? 0.2 : 0.12),
    '--radius': radius,
    '--shadow': shadow,
    '--page-bg': bg
  }
}

export function pageBackground() {
  const vars = themeVars()
  if (!themeState.backgroundUrl) {
    return { ...vars }
  }
  const url = themeState.backgroundUrl.startsWith('http')
    ? themeState.backgroundUrl
    : BASE_URL + themeState.backgroundUrl
  const overlay = isDark()
    ? 'linear-gradient(rgba(24, 22, 20, 0.72), rgba(24, 22, 20, 0.9))'
    : 'linear-gradient(rgba(255, 250, 244, 0.78), rgba(255, 250, 244, 0.94))'
  return {
    ...vars,
    backgroundImage: `${overlay}, url(${url})`,
    backgroundSize: 'cover',
    backgroundPosition: 'center',
    backgroundAttachment: 'fixed'
  }
}

export function loadThemeLocal() {
  const cached = uni.getStorageSync(THEME_KEY)
  if (cached && cached.preset) {
    Object.assign(themeState, cached)
  }
}

export function saveThemeLocal() {
  uni.setStorageSync(THEME_KEY, { ...themeState })
}

export function applyTheme(theme) {
  if (!theme) return
  Object.assign(themeState, {
    preset: theme.preset || 'warm',
    style: theme.style || 'soft',
    primaryColor: theme.primaryColor || '#A9542F',
    accentColor: theme.accentColor || '#B8894B',
    backgroundUrl: theme.backgroundUrl || ''
  })
  saveThemeLocal()
}

export function pickPreset(id) {
  const preset = presetOf(id)
  themeState.preset = id
  themeState.primaryColor = preset.primary
  themeState.accentColor = preset.accent
}

export function resetTheme() {
  Object.assign(themeState, {
    preset: 'warm',
    style: 'soft',
    primaryColor: '#A9542F',
    accentColor: '#B8894B',
    backgroundUrl: ''
  })
  saveThemeLocal()
}

export function hexToRgba(hex, alpha) {
  const value = hex.replace('#', '')
  const normalized = value.length === 3
    ? value.split('').map((c) => c + c).join('')
    : value
  const r = parseInt(normalized.slice(0, 2), 16)
  const g = parseInt(normalized.slice(2, 4), 16)
  const b = parseInt(normalized.slice(4, 6), 16)
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}
