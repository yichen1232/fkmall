import variables from '@/assets/styles/variables.module.scss'

/**
 * 侧边栏主题解析
 *
 * 若依原生只有「深色 / 浅色」两套固定配色，这里加一层：允许单独指定侧边栏底色，
 * 再根据底色亮度自动决定文字用深色还是浅色，避免出现"浅底白字"看不清的情况。
 */

/** 侧边栏底色预设，value 为空表示跟随「深色 / 浅色主题」 */
export const SIDEBAR_COLOR_PRESETS = [
  { value: '', label: '默认', preview: variables.menuBackground, description: '跟随深色/浅色主题' },
  { value: '#EEEFF2', label: '#EEEFF2', preview: '#EEEFF2', description: '浅灰，配深色文字' },
  { value: '#000000', label: '#000000', preview: '#000000', description: '纯黑，配浅色文字' }
]

/** 是否给了自定义底色 */
export function hasCustomSidebarColor(sidebarColor) {
  return Boolean(sidebarColor && String(sidebarColor).trim())
}

function toRgb(hex) {
  let value = String(hex).replace('#', '').trim()
  if (value.length === 3) {
    value = value
      .split('')
      .map((c) => c + c)
      .join('')
  }
  if (value.length !== 6 || /[^0-9a-fA-F]/.test(value)) {
    return null
  }
  return [
    parseInt(value.slice(0, 2), 16),
    parseInt(value.slice(2, 4), 16),
    parseInt(value.slice(4, 6), 16)
  ]
}

/** WCAG 相对亮度，0（黑）~ 1（白） */
export function getLuminance(hex) {
  const rgb = toRgb(hex)
  if (!rgb) {
    return 0
  }
  const [r, g, b] = rgb.map((v) => {
    const c = v / 255
    return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4)
  })
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/** 底色偏浅时需要深色文字 */
export function isLightBackground(hex) {
  return getLuminance(hex) > 0.5
}

/**
 * 解析出侧边栏实际要用的颜色
 *
 * @param {string} sideTheme   theme-dark | theme-light
 * @param {string} sidebarColor 自定义底色，空表示不覆盖
 */
export function resolveSidebarTheme(sideTheme, sidebarColor) {
  const custom = hasCustomSidebarColor(sidebarColor)
  const light = custom ? isLightBackground(sidebarColor) : sideTheme === 'theme-light'

  const backgroundColor = custom
    ? sidebarColor
    : sideTheme === 'theme-dark'
      ? variables.menuBackground
      : variables.menuLightBackground

  return {
    isLight: light,
    custom,
    backgroundColor,
    // el-menu 的默认文字色
    textColor: light ? variables.menuLightColor : variables.menuColor,
    // 子菜单悬停/次级背景：自定义底色时用半透明叠加，避免和内置的深色写死值打架
    hoverBg: light ? 'rgba(0, 0, 0, 0.06)' : 'rgba(255, 255, 255, 0.08)',
    subMenuBg: custom ? (light ? 'rgba(0, 0, 0, 0.045)' : 'rgba(255, 255, 255, 0.05)') : undefined,
    // 侧边栏顶部字标：浅底用深一档的品牌红（#e1251b 在浅灰上只有 4.08:1，压到 4.70:1），深底用白色
    logoNameColor: light ? '#d01f16' : '#ffffff',
    logoSubColor: light ? 'rgba(0, 21, 41, 0.62)' : 'rgba(255, 255, 255, 0.6)'
  }
}
