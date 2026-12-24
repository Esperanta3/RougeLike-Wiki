<template>
  <el-dialog v-model="visible" :title="`提交修改申请 · ${target?.name || ''}`" width="560px" destroy-on-close>
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="改动不会立即生效：需管理员审核通过后才会写入正式数据，并留下版本记录。"
      style="margin-bottom: 16px"
    />

    <el-form :model="form" label-width="82px">
      <el-form-item label="名称">
        <el-input v-model="form.name" maxlength="64" show-word-limit />
      </el-form-item>
      <el-form-item label="描述">
        <el-input v-model="form.description" type="textarea" :rows="4" />
      </el-form-item>
      <el-form-item v-if="targetType === 'RELIC'" label="效果">
        <el-input v-model="form.effect" type="textarea" :rows="2" />
      </el-form-item>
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

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  targetType: { type: String, required: true },
  target: { type: Object, default: null }
})

const emit = defineEmits(['update:modelValue', 'submitted'])

const submitting = ref(false)
const form = reactive({ name: '', description: '', effect: '', floorMin: 1, floorMax: 1, reason: '' })

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

// 打开时用当前数据填充表单
watch(
  () => [props.modelValue, props.target],
  () => {
    if (!props.modelValue || !props.target) {
      return
    }
    form.name = props.target.name || ''
    form.description = props.target.description || ''
    form.effect = props.target.effect || ''
    form.floorMin = props.target.floorMin ?? 1
    form.floorMax = props.target.floorMax ?? 1
    form.reason = ''
  },
  { immediate: true }
)

async function submit() {
  if (!form.reason.trim()) {
    ElMessage.warning('请填写修改理由，审核员需要依据')
    return
  }
  const after = {
    name: form.name,
    description: form.description
  }
  if (props.targetType === 'RELIC') {
    after.effect = form.effect
  } else {
    after.floorMin = form.floorMin
    after.floorMax = form.floorMax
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
