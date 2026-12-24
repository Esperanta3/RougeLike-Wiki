/**
 * 版本/申请快照的字段对比工具。
 *
 * 审核页的 before/after 与历史版本之间的 diff 共用同一套字段映射，
 * 避免两个页面出现“同一个字段两种叫法”。
 */

export const FIELD_LABELS = {
  name: '名称',
  description: '描述',
  effect: '效果',
  rarity: '稀有度',
  relicType: '类型',
  code: '编号',
  price: '行商价格',
  tradePrice: '易与价格',
  tradeable: '可否交换',
  remark: '备注',
  source: '出处',
  eventType: '事件类型',
  floorMin: '层数下限',
  floorMax: '层数上限',
  repeatable: '能否重复',
  category: '类别',
  kind: '类型',
  stages: '阶段效果'
}

/** 后端快照可能是 JSON 字符串，也可能已经是对象。 */
export function parseSnapshot(input) {
  if (!input) {
    return {}
  }
  if (typeof input === 'object') {
    return input
  }
  try {
    return JSON.parse(input)
  } catch {
    return {}
  }
}

/** 阶段效果是数组，直接 String() 会变成 [object Object]，这里转成逐行文本。 */
export function formatValue(field, value) {
  if (field === 'stages' && Array.isArray(value)) {
    return value
      .map((stage, index) => `${stage.stageOrder ?? index + 1}. ${stage.stageName || ''}：${stage.effect || ''}`)
      .join('\n')
  }
  if (value === null || value === undefined || value === '') {
    return '（空）'
  }
  return value
}

/**
 * 对比两个快照，只返回真正变化的字段。
 *
 * before 传空对象时可用于展示某版本的完整内容（例如历史中的第一个版本）。
 *
 * 修改申请的 after 是“补丁”而不是完整记录：没提交的字段表示不修改，
 * 不是清空。因此审核时传 onlyAfterKeys=true，只检查补丁里出现的字段。
 */
export function diffSnapshots(beforeInput, afterInput, { onlyAfterKeys = false } = {}) {
  const before = parseSnapshot(beforeInput)
  const after = parseSnapshot(afterInput)
  const keys = onlyAfterKeys
    ? new Set(Object.keys(after))
    : new Set([...Object.keys(before), ...Object.keys(after)])
  const fieldOrder = Object.keys(FIELD_LABELS)
  return [...keys]
    .filter((key) => FIELD_LABELS[key])
    .sort((a, b) => fieldOrder.indexOf(a) - fieldOrder.indexOf(b))
    .map((key) => {
      const beforeText = formatValue(key, before[key])
      const afterText = formatValue(key, after[key])
      return { field: FIELD_LABELS[key], before: beforeText, after: afterText }
    })
    .filter((row) => String(row.before) !== String(row.after))
}
