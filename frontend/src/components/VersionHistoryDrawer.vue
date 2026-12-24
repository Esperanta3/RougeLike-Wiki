<template>
  <el-drawer
    v-model="visible"
    :title="targetName ? `历史版本 · ${targetName}` : '历史版本'"
    :size="drawerSize"
    append-to-body
  >
    <div v-loading="loading" class="history-body">
      <div class="history-head">
        <div>
          <div class="history-tip">
            审核通过或管理员回滚后都会追加一个版本，旧版本不会被删除。
          </div>
          <div v-if="revisions.length" class="history-count">共 {{ revisions.length }} 个历史版本</div>
        </div>
        <el-button :icon="Refresh" size="small" @click="load">刷新</el-button>
      </div>

      <el-empty
        v-if="!loading && revisions.length === 0"
        description="暂无历史版本，审核通过一条修改申请后才会生成第一个快照。"
      />

      <template v-else-if="revisions.length">
        <div class="version-list">
          <button
            v-for="(revision, index) in revisions"
            :key="revision.id"
            type="button"
            class="version-item"
            :class="{ active: revision.id === selectedId }"
            @click="selectedId = revision.id"
          >
            <div class="version-main">
              <div class="version-title">
                <span class="version-number">v{{ revision.versionNo }}</span>
                <el-tag v-if="index === 0" size="small" type="success" effect="plain">最新</el-tag>
                <span class="version-summary">{{ revision.changeSummary || '版本快照' }}</span>
              </div>
              <div class="version-meta">
                {{ revision.operatorName || `用户 #${revision.operatorId}` }}
                <template v-if="revision.createTime"> · {{ revision.createTime }}</template>
                <template v-if="revision.editRequestId"> · 来源申请 #{{ revision.editRequestId }}</template>
              </div>
            </div>
            <el-icon class="version-arrow"><ArrowRight /></el-icon>
          </button>
        </div>

        <template v-if="selected">
          <div class="diff-head">
            <div>
              <span class="detail-section-title diff-title">版本对比</span>
              <span class="diff-caption">{{ compareCaption }}</span>
            </div>
            <el-button
              v-if="userStore.isAdmin"
              type="warning"
              plain
              :loading="rollingBack"
              @click="doRollback"
            >
              回滚到 v{{ selected.versionNo }}
            </el-button>
          </div>

          <el-alert
            v-if="!base"
            type="info"
            :closable="false"
            show-icon
            title="这是该目标的首个快照，没有更早版本；下方展示这个版本的完整内容。"
            class="history-alert"
          />
          <el-alert
            v-else
            type="info"
            :closable="false"
            show-icon
            :title="`展示从 v${base.versionNo} 到 v${selected.versionNo} 的字段变化`"
            class="history-alert"
          />

          <el-table :data="diffs" size="small" border empty-text="这两个版本的内容相同">
            <el-table-column prop="field" label="字段" width="110" />
            <el-table-column :label="base ? `v${base.versionNo}（基准）` : '初始'">
              <template #default="{ row }">
                <span class="diff-old">{{ row.before }}</span>
              </template>
            </el-table-column>
            <el-table-column :label="`v${selected.versionNo}（目标）`">
              <template #default="{ row }">
                <span class="diff-new">{{ row.after }}</span>
              </template>
            </el-table-column>
          </el-table>

          <p v-if="userStore.isAdmin" class="rollback-hint">
            回滚会把该版本的内容写回主表并生成一个新的版本号，当前版本仍然保留，可以再次回滚。
          </p>
          <p v-else class="rollback-hint">历史版本公开可查，回滚操作仅限管理员。</p>
        </template>
      </template>
    </div>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight, Refresh } from '@element-plus/icons-vue'
import { editRequestApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { diffSnapshots } from '@/utils/diff'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  targetType: { type: String, required: true },
  targetId: { type: Number, default: null },
  targetName: { type: String, default: '' }
})

const emit = defineEmits(['update:modelValue', 'rolled-back'])

const userStore = useUserStore()
const loading = ref(false)
const rollingBack = ref(false)
const revisions = ref([])
const selectedId = ref(null)
const drawerSize = window.innerWidth < 768 ? '94%' : '760px'

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const selected = computed(() => revisions.value.find((item) => item.id === selectedId.value) || null)

// 版本号倒序排列，所以 selected 的下一个元素就是它之前的一版
const base = computed(() => {
  if (!selected.value) {
    return null
  }
  const index = revisions.value.findIndex((item) => item.id === selected.value.id)
  return revisions.value[index + 1] || null
})

const diffs = computed(() => {
  if (!selected.value) {
    return []
  }
  return diffSnapshots(base.value?.snapshotJson || {}, selected.value.snapshotJson)
})

const compareCaption = computed(() => {
  if (!selected.value) {
    return ''
  }
  return base.value
    ? `v${base.value.versionNo} → v${selected.value.versionNo}`
    : `v${selected.value.versionNo} 完整内容`
})

watch(
  () => [props.modelValue, props.targetType, props.targetId],
  ([open]) => {
    if (open) {
      selectedId.value = null
      load()
    }
  }
)

async function load() {
  if (!props.targetId) {
    revisions.value = []
    return
  }
  loading.value = true
  try {
    const { data } = await editRequestApi.revisions({
      targetType: props.targetType,
      targetId: props.targetId
    })
    revisions.value = data
    if (!data.some((item) => item.id === selectedId.value)) {
      selectedId.value = data[0]?.id ?? null
    }
  } finally {
    loading.value = false
  }
}

async function doRollback() {
  if (!selected.value) {
    return
  }
  const currentLatest = revisions.value[0]
  const nextVersion = (currentLatest?.versionNo || 0) + 1
  try {
    await ElMessageBox.confirm(
      `将把「${props.targetName || '该数据'}」恢复为 v${selected.value.versionNo} 的内容，` +
        `并生成新的 v${nextVersion}。当前版本不会被删除，之后仍可再次回滚。`,
      '回滚历史版本',
      {
        confirmButtonText: '确认回滚',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch {
    return
  }

  rollingBack.value = true
  try {
    const restoreVersion = selected.value.versionNo
    const { data } = await editRequestApi.rollback(selected.value.id)
    selectedId.value = data.id
    await load()
    emit('rolled-back', data)
    ElMessage.success(`已回滚到 v${restoreVersion}，并生成新版本 v${data.versionNo}`)
  } catch {
    // 业务错误已由 axios 拦截器统一提示；这里避免产生未处理的 Promise 拒绝
  } finally {
    rollingBack.value = false
  }
}
</script>

<style scoped>
.history-body {
  min-height: 160px;
}

.history-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 14px;
}

.history-tip {
  font-size: 13px;
  line-height: 1.7;
  color: var(--wiki-text-secondary);
}

.history-count {
  margin-top: 4px;
  font-size: 12px;
  color: var(--wiki-text-muted);
}

.version-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 280px;
  overflow-y: auto;
  padding-right: 4px;
}

.version-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
  padding: 11px 12px;
  text-align: left;
  color: var(--wiki-text);
  font: inherit;
  cursor: pointer;
  background: rgba(255, 255, 255, 0.035);
  border: 1px solid var(--wiki-border-soft);
  border-radius: 10px;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.version-item:hover {
  background: rgba(255, 255, 255, 0.065);
}

.version-item.active {
  border-color: var(--theme-accent, var(--wiki-accent));
  background: rgba(214, 245, 70, 0.07);
}

.version-main {
  min-width: 0;
}

.version-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.version-number {
  font-weight: 700;
  color: var(--theme-accent, var(--wiki-accent));
}

.version-summary {
  font-size: 13px;
}

.version-meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--wiki-text-muted);
}

.version-arrow {
  flex: none;
  color: var(--wiki-text-muted);
}

.diff-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin: 22px 0 10px;
}

.diff-title {
  display: inline;
  margin: 0;
}

.diff-caption {
  margin-left: 8px;
  font-size: 12px;
  color: var(--wiki-text-muted);
}

.history-alert {
  margin-bottom: 12px;
}

.rollback-hint {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--wiki-text-muted);
}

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
</style>
