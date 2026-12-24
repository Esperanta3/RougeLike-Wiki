/**
 * 主题强调色对应的 CSS 类名。
 *
 * 全站现在统一使用青柠绿 rgba(214, 245, 70, 1)，两个主题类都映射到同一强调色；
 * 保留类名是为了后续如果重新区分主题色时只需改这里即可。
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

/**
 * 易与节点是「岁的界园志异」特有的玩法，黑流树海没有易与价格。
 */
export function themeSupportsTradePrice(themeName) {
  return String(themeName || '').includes('界园')
}
