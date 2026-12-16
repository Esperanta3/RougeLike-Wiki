/**
 * 主题强调色对应的 CSS 类名。
 *
 * 黑流树海 → 青色 rgba(128, 206, 214, 1) → .theme-bl
 * 岁的界园志异 → 绿色 rgba(126, 214, 178, 1) → .theme-jy
 *
 * 数据接口返回的是 themeName 而不是 code，所以按名称匹配。
 */
export function themeClassOf(themeName) {
  const text = String(themeName || '')
  if (text.includes('黑流')) {
    return 'theme-bl'
  }
  if (text.includes('界园')) {
    return 'theme-jy'
  }
  return ''
}
