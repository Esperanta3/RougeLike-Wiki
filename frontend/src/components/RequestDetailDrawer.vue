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
      <p v-if="request.action === 'UPDATE'" class="diff-scope">
        仅显示本次申请提交修改的字段，未列出的字段不会被改动。
      </p>
      <p v-else-if="request.action === 'CREATE'" class="diff-scope">以下为申请新增的数据。</p>
      <p v-else-if="request.action === 'DELETE'" class="diff-scope">申请删除整条数据，不涉及字段级差异。</p>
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
import { diffSnapshots } from '@/utils/diff'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  request: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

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

// 逐字段对比 before / after，只展示真正变化的部分
const diffs = computed(() =>
  props.request
    ? diffSnapshots(props.request.beforeJson, props.request.afterJson, { onlyAfterKeys: true })
    : []
)
</script>

<style scoped>
.diff-old {
  color: #ff8a8a;
  text-decoration: line-through;
  word-break: break-all;
}

.diff-new {
  color: #d6f546;
  font-weight: 600;
  word-break: break-all;
}

.diff-scope {
  margin: -2px 0 10px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--wiki-text-muted);
}
</style>
