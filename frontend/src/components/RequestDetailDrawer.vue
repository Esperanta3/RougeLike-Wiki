<template>
  <el-drawer v-model="visible" :title="`申请 #${request?.id || ''}`" size="620px">
    <template v-if="request">
      <el-descriptions :column="2" size="small" border>
        <el-descriptions-item label="目标">
          {{ targetLabel }} · {{ request.targetName }}
        </el-descriptions-item>
        <el-descriptions-item label="操作">{{ actionLabel }}</el-descriptions-item>
        <el-descriptions-item label="提交人">{{ request.userNickname || request.userId }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ request.createTime }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType" size="small">{{ statusLabel }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="审核人">{{ request.reviewerName || '—' }}</el-descriptions-item>
      </el-descriptions>

      <p class="detail-section-title">修改理由</p>
      <div class="detail-text">{{ request.reason || '（未填写）' }}</div>

      <template v-if="request.reviewComment">
        <p class="detail-section-title">审核意见</p>
        <div class="detail-text">{{ request.reviewComment }}</div>
      </template>

      <p class="detail-section-title">字段差异</p>
      <el-table :data="diffs" size="small" border empty-text="没有字段差异">
        <el-table-column prop="field" label="字段" width="110" />
        <el-table-column label="修改前">
          <template #default="{ row }">
            <span class="diff-old">{{ row.before }}</span>
          </template>
        </el-table-column>
        <el-table-column label="修改后">
          <template #default="{ row }">
            <span class="diff-new">{{ row.after }}</span>
          </template>
        </el-table-column>
      </el-table>
    </template>
  </el-drawer>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  request: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const FIELD_LABELS = {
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
  coinType: '通宝类别',
  stages: '阶段效果'
}

const TARGET_LABELS = { RELIC: '藏品', EVENT: '事件', COIN: '通宝', PART: '零件', MODIFIER: '词条' }

const targetLabel = computed(() => TARGET_LABELS[props.request?.targetType] || '数据')

const actionLabel = computed(
  () => ({ CREATE: '新增', UPDATE: '修改', DELETE: '删除' })[props.request?.action] || props.request?.action
)

const statusLabel = computed(
  () => ({ PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回' })[props.request?.status] || props.request?.status
)

const statusType = computed(
  () => ({ PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' })[props.request?.status] || 'info'
)

function parse(json) {
  if (!json) {
    return {}
  }
  try {
    return JSON.parse(json)
  } catch {
    return {}
  }
}

// 逐字段对比 before / after，只展示真正变化的部分
const diffs = computed(() => {
  if (!props.request) {
    return []
  }
  const before = parse(props.request.beforeJson)
  const after = parse(props.request.afterJson)
  const keys = new Set([...Object.keys(before), ...Object.keys(after)])
  const result = []
  for (const key of keys) {
    if (!FIELD_LABELS[key]) {
      continue
    }
    const beforeText = formatValue(key, before[key])
    const afterText = formatValue(key, after[key])
    if (JSON.stringify(beforeText) === JSON.stringify(afterText)) {
      continue
    }
    result.push({
      field: FIELD_LABELS[key],
      before: beforeText ?? '（空）',
      after: afterText ?? '（空）'
    })
  }
  return result
})

// 阶段效果是一个数组，直接 String() 会变成 [object Object]，这里转成逐行文本
function formatValue(field, value) {
  if (field === 'stages' && Array.isArray(value)) {
    return value
      .map((stage, index) => `${stage.stageOrder ?? index + 1}. ${stage.stageName || ''}：${stage.effect || ''}`)
      .join('\n')
  }
  return value
}
</script>

<style scoped>
.diff-old {
  color: #b42318;
  text-decoration: line-through;
  word-break: break-all;
}

.diff-new {
  color: #067647;
  font-weight: 600;
  word-break: break-all;
}
</style>
