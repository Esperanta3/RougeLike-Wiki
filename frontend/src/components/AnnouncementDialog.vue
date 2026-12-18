<template>
  <el-dialog
    v-model="visible"
    class="announcement-dialog"
    width="520px"
    align-center
    append-to-body
    :show-close="false"
    :close-on-click-modal="false"
    :close-on-press-escape="true"
  >
    <template #header>
      <div class="announcement-header">
        <span class="announcement-dot" />
        <span class="announcement-title">管理员动态</span>
        <span class="announcement-countdown">{{ countdown }}s 后自动关闭</span>
      </div>
    </template>

    <div class="announcement-body">
      <div class="announcement-tip">最近的管理员修复与更新记录</div>
      <ul class="announcement-list">
        <li v-for="item in logs" :key="item.id" class="announcement-item">
          <span class="announcement-op">{{ item.operation }}</span>
          <span class="announcement-meta">{{ item.username }} · {{ formatTime(item.createTime) }}</span>
        </li>
      </ul>
    </div>

    <template #footer>
      <el-button type="primary" @click="visible = false">
        知道了{{ countdown > 0 ? `（${countdown}s）` : '' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  logs: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:modelValue'])

const AUTO_CLOSE_SECONDS = 5
const countdown = ref(AUTO_CLOSE_SECONDS)
let timer = null

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

function stopTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

function startTimer() {
  stopTimer()
  countdown.value = AUTO_CLOSE_SECONDS
  timer = setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) {
      stopTimer()
      visible.value = false
    }
  }, 1000)
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      startTimer()
    } else {
      stopTimer()
    }
  },
  { immediate: true }
)

onBeforeUnmount(stopTimer)

function formatTime(value) {
  if (!value) {
    return ''
  }
  return String(value).replace('T', ' ').slice(0, 16)
}
</script>
