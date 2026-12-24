import { defineStore } from 'pinia'
import { ref } from 'vue'

const STORAGE_KEY = 'aura-admin-prefs'

export interface AccentPreset {
  name: string
  color: string
}

/** 可选主题色：面板色板与 store 共用同一份定义 */
export const ACCENTS: Record<string, AccentPreset> = {
  blue: { name: '明亮蓝', color: '#377dff' },
  teal: { name: '青碧绿', color: '#13a684' },
  violet: { name: '紫罗兰', color: '#7a5af8' },
  amber: { name: '暖琥珀', color: '#e6a23c' },
  rose: { name: '绯樱红', color: '#f56c6c' },
}

export const APPEARANCES = [
  { key: 'light', label: '浅色' },
  { key: 'dark', label: '暗色' },
  { key: 'system', label: '跟随系统' },
] as const

export const RADIUS_PRESETS: Record<string, { xs: string; sm: string; md: string; lg: string; xl: string }> = {
  small: { xs: '3px', sm: '4px', md: '6px', lg: '6px', xl: '6px' },
  medium: { xs: '4px', sm: '5px', md: '8px', lg: '8px', xl: '8px' },
  large: { xs: '6px', sm: '8px', md: '12px', lg: '12px', xl: '12px' },
}

export const RADII = [
  { key: 'small', label: '小' },
  { key: 'medium', label: '中' },
  { key: 'large', label: '大' },
]

export const CARD_STYLES = [
  { key: 'border', label: '边框' },
  { key: 'shadow', label: '阴影' },
]

export const MENU_LAYOUTS = [
  { key: 'dual', label: '双列' },
  { key: 'left', label: '左侧' },
  { key: 'top', label: '顶部' },
  { key: 'mixed', label: '混合' },
  { key: 'hover', label: '悬浮' },
  { key: 'sidebar', label: '侧边栏' },
] as const

const MENU_LAYOUT_KEYS: string[] = MENU_LAYOUTS.map((item) => item.key)

function readPrefs(): Record<string, unknown> {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}') || {}
  } catch {
    return {}
  }
}

function hexToRgb(hex: string): [number, number, number] {
  const value = String(hex).replace('#', '')
  const full =
    value.length === 3
      ? value
          .split('')
          .map((char) => char + char)
          .join('')
      : value
  const num = parseInt(full, 16)
  return [(num >> 16) & 255, (num >> 8) & 255, num & 255]
}

/** 把颜色 a 向颜色 b 混合 weight 比例，输出 rgb() */
function mix(hexA: string, hexB: string, weight: number): string {
  const a = hexToRgb(hexA)
  const b = hexToRgb(hexB)
  const c = a.map((value, index) => Math.round(value * (1 - weight) + b[index] * weight))
  return `rgb(${c[0]}, ${c[1]}, ${c[2]})`
}

/** 模板自带的 UI 偏好 store：主题、主题色、圆角、卡片样式、侧栏折叠、移动端抽屉与视口判断。 */
export const useAppStore = defineStore('app', () => {
  const saved = readPrefs()

  const appearance = ref<'light' | 'dark' | 'system'>(
    APPEARANCES.some((item) => item.key === saved.appearance)
      ? (saved.appearance as 'light' | 'dark' | 'system')
      : saved.theme === 'dark'
        ? 'dark'
        : 'light',
  )
  const theme = ref<'light' | 'dark'>(saved.theme === 'dark' ? 'dark' : 'light')
  const accent = ref(typeof saved.accent === 'string' && ACCENTS[saved.accent] ? saved.accent : 'blue')
  const radius = ref(
    typeof saved.radius === 'string' && RADIUS_PRESETS[saved.radius] ? saved.radius : 'medium',
  )
  const cardStyle = ref(saved.cardStyle === 'shadow' ? 'shadow' : 'border')
  // 兼容旧版本保存的 side 值，统一迁移为双列布局
  const savedLayout = saved.menuLayout === 'side' ? 'dual' : saved.menuLayout
  const menuLayout = ref<'dual' | 'left' | 'top' | 'mixed' | 'hover' | 'sidebar'>(
    typeof savedLayout === 'string' && MENU_LAYOUT_KEYS.includes(savedLayout)
      ? (savedLayout as 'dual' | 'left' | 'top' | 'mixed' | 'hover' | 'sidebar')
      : 'dual',
  )

  // 当前激活的一级模块，侧栏与混合布局顶栏共用
  const activeModuleKey = ref('')

  // 双列布局：左侧图标列是否显示文字、子菜单是否自动隐藏（悬停展开）
  const dualShowText = ref(Boolean(saved.dualShowText))
  const dualAutoHide = ref(Boolean(saved.dualAutoHide))

  const sidebarCollapsed = ref(Boolean(saved.sidebarCollapsed))
  const mobileOpen = ref(false)
  const isMobile = ref(false)

  const systemDark = window.matchMedia('(prefers-color-scheme: dark)')

  function applyAccent() {
    const root = document.documentElement
    const preset = ACCENTS[accent.value] || ACCENTS.blue
    const hex = preset.color
    const [r, g, b] = hexToRgb(hex)
    const dark = theme.value === 'dark'
    const mixBase = dark ? '#141414' : '#ffffff'

    root.style.setProperty('--primary', dark ? mix(hex, '#ffffff', 0.24) : hex)
    root.style.setProperty('--primary-rgb', `${r}, ${g}, ${b}`)
    root.style.setProperty(
      '--primary-strong',
      dark ? mix(hex, '#ffffff', 0.36) : mix(hex, '#000000', 0.2),
    )
    root.style.setProperty(
      '--primary-soft',
      dark ? `rgba(${r}, ${g}, ${b}, 0.2)` : mix(hex, '#ffffff', 0.84),
    )
    root.style.setProperty(
      '--primary-softer',
      dark ? `rgba(${r}, ${g}, ${b}, 0.12)` : mix(hex, '#ffffff', 0.9),
    )
    root.style.setProperty(
      '--primary-border',
      dark ? `rgba(${r}, ${g}, ${b}, 0.5)` : mix(hex, '#ffffff', 0.5),
    )
    root.style.setProperty('--el-color-primary-light-3', mix(hex, mixBase, 0.3))
    root.style.setProperty('--el-color-primary-light-5', mix(hex, mixBase, 0.5))
    root.style.setProperty('--el-color-primary-light-7', mix(hex, mixBase, 0.7))
    root.style.setProperty('--el-color-primary-light-8', mix(hex, mixBase, 0.8))
    root.style.setProperty('--el-color-primary-light-9', mix(hex, mixBase, 0.9))
    root.style.setProperty(
      '--el-color-primary-dark-2',
      dark ? mix(hex, '#ffffff', 0.3) : mix(hex, '#000000', 0.2),
    )
    root.style.setProperty('--tone-indigo', dark ? mix(hex, '#ffffff', 0.24) : hex)
    root.style.setProperty(
      '--tone-indigo-soft',
      dark ? `rgba(${r}, ${g}, ${b}, 0.2)` : mix(hex, '#ffffff', 0.84),
    )
    root.style.setProperty('--chart-1', dark ? mix(hex, '#ffffff', 0.24) : hex)
  }

  function applyRadius() {
    const preset = RADIUS_PRESETS[radius.value] || RADIUS_PRESETS.medium
    const root = document.documentElement
    root.style.setProperty('--radius-xs', preset.xs)
    root.style.setProperty('--radius-sm', preset.sm)
    root.style.setProperty('--radius-md', preset.md)
    root.style.setProperty('--radius-lg', preset.lg)
    root.style.setProperty('--radius-xl', preset.xl)
    root.style.setProperty('--el-border-radius-base', preset.sm)
  }

  function applyCardStyle() {
    document.documentElement.dataset.card = cardStyle.value
  }

  function applyMenuLayout() {
    document.documentElement.dataset.menuLayout = menuLayout.value
  }

  function applyTheme() {
    theme.value =
      appearance.value === 'system' ? (systemDark.matches ? 'dark' : 'light') : appearance.value
    const root = document.documentElement
    root.dataset.theme = theme.value
    // Element Plus 的暗色变量挂在 html.dark 上，这里保持同步
    root.classList.toggle('dark', theme.value === 'dark')
    const meta = document.querySelector('meta[name="theme-color"]')
    if (meta) meta.setAttribute('content', theme.value === 'dark' ? '#141414' : '#f8f9fb')
    applyAccent()
  }

  function persist() {
    try {
      localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({
          theme: theme.value,
          appearance: appearance.value,
          accent: accent.value,
          radius: radius.value,
          cardStyle: cardStyle.value,
          menuLayout: menuLayout.value,
          dualShowText: dualShowText.value,
          dualAutoHide: dualAutoHide.value,
          sidebarCollapsed: sidebarCollapsed.value,
        }),
      )
    } catch {
      /* 忽略隐私模式下的存储异常 */
    }
  }

  function setAppearance(value: string) {
    if (!APPEARANCES.some((item) => item.key === value)) return
    appearance.value = value as 'light' | 'dark' | 'system'
    applyTheme()
    persist()
  }

  function toggleTheme() {
    appearance.value = theme.value === 'light' ? 'dark' : 'light'
    applyTheme()
    persist()
  }

  function setTheme(value: string) {
    appearance.value = value === 'dark' ? 'dark' : 'light'
    applyTheme()
    persist()
  }

  function setAccent(key: string) {
    if (!ACCENTS[key]) return
    accent.value = key
    applyAccent()
    persist()
  }

  function setRadius(key: string) {
    if (!RADIUS_PRESETS[key]) return
    radius.value = key
    applyRadius()
    persist()
  }

  function setCardStyle(key: string) {
    if (!CARD_STYLES.some((item) => item.key === key)) return
    cardStyle.value = key
    applyCardStyle()
    persist()
  }

  function setMenuLayout(key: string) {
    if (!MENU_LAYOUTS.some((item) => item.key === key)) return
    menuLayout.value = key as 'dual' | 'left' | 'top' | 'mixed' | 'hover' | 'sidebar'
    // 切换布局后侧栏保持展开，避免切到顶部布局时留下折叠状态
    sidebarCollapsed.value = false
    applyMenuLayout()
    persist()
  }

  function setActiveModuleKey(key: string) {
    activeModuleKey.value = key || ''
  }

  function toggleDualShowText() {
    dualShowText.value = !dualShowText.value
    persist()
  }

  function toggleDualAutoHide() {
    dualAutoHide.value = !dualAutoHide.value
    persist()
  }

  function resetTheme() {
    appearance.value = 'light'
    accent.value = 'blue'
    radius.value = 'medium'
    cardStyle.value = 'border'
    menuLayout.value = 'dual'
    dualShowText.value = false
    dualAutoHide.value = false
    applyTheme()
    applyRadius()
    applyCardStyle()
    applyMenuLayout()
    persist()
  }

  function toggleSidebar() {
    if (isMobile.value) {
      mobileOpen.value = !mobileOpen.value
      return
    }
    // 双列布局的收起由「固定子菜单」控制：自动隐藏后悬停图标列展开
    if (menuLayout.value === 'dual') {
      dualAutoHide.value = !dualAutoHide.value
      persist()
      return
    }
    sidebarCollapsed.value = !sidebarCollapsed.value
    persist()
  }

  function closeMobile() {
    mobileOpen.value = false
  }

  function expandSidebar() {
    if (!isMobile.value) {
      sidebarCollapsed.value = false
      persist()
    }
  }

  function initViewport() {
    const mql = window.matchMedia('(max-width: 1023px)')
    const update = () => {
      isMobile.value = mql.matches
      if (!mql.matches) mobileOpen.value = false
    }
    update()
    mql.addEventListener('change', update)

    systemDark.addEventListener('change', () => {
      if (appearance.value === 'system') applyTheme()
    })
  }

  applyTheme()
  applyRadius()
  applyCardStyle()
  applyMenuLayout()

  return {
    theme,
    appearance,
    accent,
    radius,
    cardStyle,
    menuLayout,
    activeModuleKey,
    dualShowText,
    dualAutoHide,
    sidebarCollapsed,
    mobileOpen,
    isMobile,
    toggleTheme,
    setTheme,
    setAppearance,
    setAccent,
    setRadius,
    setCardStyle,
    setMenuLayout,
    setActiveModuleKey,
    toggleDualShowText,
    toggleDualAutoHide,
    resetTheme,
    toggleSidebar,
    closeMobile,
    expandSidebar,
    initViewport,
  }
})
