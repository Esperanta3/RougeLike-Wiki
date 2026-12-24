const ROMAN = ['', 'I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII']

/**
 * 事件层数展示：普通层数换算成罗马数字，0/0 是界园的「岁兽残识」特殊区域。
 */
export function floorLabel(min, max) {
  if (min === 0 && max === 0) {
    return '岁兽残识'
  }
  const start = ROMAN[min] || min
  const end = ROMAN[max] || max
  return start === end ? `区域 ${start}` : `区域 ${start}–${end}`
}
