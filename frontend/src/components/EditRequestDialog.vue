<template>
  <el-dialog v-model="visible" :title="`提交修改申请 · ${target?.name || ''}`" width="620px" destroy-on-close>
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="只提交发生变化的字段：需管理员审核通过后才会写入正式数据，并留下版本记录。"
      style="margin-bottom: 16px"
    />

    <el-form :model="form" label-width="82px">
      <el-form-item label="名称" required>
        <el-input v-model="form.name" maxlength="64" show-word-limit />
      </el-form-item>

      <template v-if="targetType === 'RELIC'">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="编号">
              <el-input v-model="form.code" maxlength="16" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="稀有度">
              <el-select v-model="form.rarity" clearable placeholder="未标注" style="width: 100%">
                <el-option v-for="level in ['t0', 't1', 't2', 't3']" :key="level" :label="level" :value="level" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="类型">
          <el-select
            v-model="form.relicType"
            filterable
            allow-create
            default-first-option
            style="width: 100%"
          >
            <el-option v-for="type in relicTypeOptions" :key="type" :label="type" :value="type" />
          </el-select>
        </el-form-item>
      </template>

      <el-form-item label="描述">
        <el-input v-model="form.description" type="textarea" :rows="4" />
      </el-form-item>
      <el-form-item v-if="targetType === 'RELIC'" label="效果">
        <el-input v-model="form.effect" type="textarea" :rows="2" />
      </el-form-item>

      <template v-if="targetType === 'RELIC'">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="行商价格">
              <el-input-number
                v-model="form.price"
                :min="0"
                :max="999"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="showTradePrice" :span="12">
            <el-form-item label="易与价格">
              <el-input-number
                v-model="form.tradePrice"
                :min="0"
                :max="999"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="可否交换">
          <el-radio-group v-model="form.tradeable">
            <el-radio :value="1">可交换</el-radio>
            <el-radio :value="0">不可交换</el-radio>
            <el-radio :value="null">未标注</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" />
        </el-form-item>
      </template>

      <el-form-item v-if="targetType === 'EVENT'" label="层数">
        <div style="display: flex; gap: 8px; align-items: center">
          <el-input-number v-model="form.floorMin" :min="0" :max="12" controls-position="right" />
          <span>至</span>
          <el-input-number v-model="form.floorMax" :min="0" :max="12" controls-position="right" />
        </div>
        <div class="floor-hint">「岁兽残识」等特殊事件填写 0 至 0</div>
      </el-form-item>
      <el-form-item label="修改理由">
        <el-input
          v-model="form.reason"
          type="textarea"
          :rows="2"
          maxlength="200"
          show-word-limit
          placeholder="说明依据，例如：实机测试结果、官方文案更新"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">提交审核</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { editRequestApi } from '@/api'
import { themeSupportsTradePrice } from '@/utils/theme'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  targetType: { type: String, required: true },
  target: { type: Object, default: null },
  // 藏品类型下拉的可选项，由藏品页传入
  relicTypes: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:modelValue', 'submitted'])

const RELIC_FIELDS = ['name', 'code', 'rarity', 'relicType', 'description', 'effect', 'price', 'tradePrice', 'tradeable', 'remark']
const EVENT_FIELDS = ['name', 'description', 'floorMin', 'floorMax']

const submitting = ref(false)
const form = reactive({
  name: '',
  code: '',
  rarity: null,
  relicType: '',
  description: '',
  effect: '',
  price: null,
  tradePrice: null,
  tradeable: null,
  remark: '',
  floorMin: 1,
  floorMax: 1,
  reason: ''
})
const initial = reactive({})

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const showTradePrice = computed(() =>
  props.targetType === 'RELIC' && themeSupportsTradePrice(props.target?.themeName)
)

const relicTypeOptions = computed(() => {
  if (props.relicTypes.length) {
    return props.relicTypes
  }
  return form.relicType ? [form.relicType] : []
})

// 打开时用当前数据填充表单
watch(
  () => [props.modelValue, props.target],
  () => {
    if (!props.modelValue || !props.target) {
      return
    }
    form.name = props.target.name || ''
    form.code = props.target.code || ''
    form.rarity = props.target.rarity ?? null
    form.relicType = props.target.relicType || ''
    form.description = props.target.description || ''
    form.effect = props.target.effect || ''
    form.price = props.target.price ?? null
    form.tradePrice = props.target.tradePrice ?? null
    form.tradeable = props.target.tradeable ?? null
    form.remark = props.target.remark || ''
    form.floorMin = props.target.floorMin ?? 1
    form.floorMax = props.target.floorMax ?? 1
    form.reason = ''

    // 记下打开弹窗时的字段值，提交时只发送真正改动过的字段
    initial.name = form.name
    initial.code = form.code
    initial.rarity = form.rarity
    initial.relicType = form.relicType
    initial.description = form.description
    initial.effect = form.effect
    initial.price = form.price
    initial.tradePrice = form.tradePrice
    initial.tradeable = form.tradeable
    initial.remark = form.remark
    initial.floorMin = form.floorMin
    initial.floorMax = form.floorMax
  },
  { immediate: true }
)

function normalizeForSubmit(field, value) {
  if (['rarity', 'price', 'tradePrice', 'tradeable', 'floorMin', 'floorMax'].includes(field)) {
    return value === undefined || value === '' ? null : value
  }
  return value ?? ''
}

function collectChanges() {
  const fields = props.targetType === 'RELIC' ? RELIC_FIELDS : EVENT_FIELDS
  const after = {}
  for (const field of fields) {
    if (field === 'tradePrice' && !showTradePrice.value) {
      continue
    }
    const value = normalizeForSubmit(field, form[field])
    if (value !== initial[field]) {
      after[field] = value
    }
  }
  return after
}

async function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('名称不能为空')
    return
  }
  if (props.targetType === 'EVENT') {
    if (form.floorMin == null || form.floorMax == null) {
      ElMessage.warning('请填写出现的层数范围')
      return
    }
    if (form.floorMin > form.floorMax) {
      ElMessage.warning('层数下限不能大于上限')
      return
    }
  }
  if (!form.reason.trim()) {
    ElMessage.warning('请填写修改理由，审核员需要依据')
    return
  }

  const after = collectChanges()
  if (Object.keys(after).length === 0) {
    ElMessage.warning('没有检测到字段修改')
    return
  }

  submitting.value = true
  try {
    await editRequestApi.submit({
      targetType: props.targetType,
      targetId: props.target.id,
      action: 'UPDATE',
      after,
      reason: form.reason
    })
    ElMessage.success('已提交，等待管理员审核')
    visible.value = false
    emit('submitted')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.floor-hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--wiki-text-muted);
}
</style>
