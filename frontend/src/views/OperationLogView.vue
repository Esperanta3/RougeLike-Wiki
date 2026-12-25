<template>
  <div>
    <h2 class="wiki-page-title">操作日志</h2>
    <p class="wiki-page-desc">
      记录录入、修改、审核与回滚等关键操作，包含请求参数、耗时和成功状态；点击某一行可查看完整详情。
    </p>

    <div class="wiki-panel">
      <div class="wiki-filter">
        <el-input
          v-model="query.keyword"
          class="log-keyword"
          placeholder="用户 / 操作 / 模块 / 接口"
          clearable
          :prefix-icon="Search"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-select v-model="query.success" placeholder="全部结果" clearable @change="reload">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="reload">筛选</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button :icon="Refresh" @click="loadList">刷新</el-button>
      </div>
    </div>

    <div class="wiki-panel" style="margin-top: 16px">
      <el-table
        v-loading="loading"
        :data="list"
        class="log-table"
        empty-text="暂无操作日志"
        @row-click="openDetail"
      >
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="用户" width="110">
          <template #default="{ row }">{{ row.username || '—' }}</template>
        </el-table-column>
        <el-table-column prop="operation" label="操作" min-width="150" />
        <el-table-column label="模块" width="110">
          <template #default="{ row }">{{ moduleLabel(row.module) }}</template>
        </el-table-column>
        <el-table-column label="结果" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.success === 1 ? 'success' : 'danger'" effect="plain">
              {{ row.success === 1 ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="92">
          <template #default="{ row }">
            {{ row.costMs != null ? `${row.costMs} ms` : '—' }}
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" width="140" />
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="loadList"
          @size-change="reload"
        />
      </div>
    </div>

    <el-drawer
      v-model="detailVisible"
      :title="detail ? `日志 #${detail.id}` : '日志详情'"
      size="560px"
      append-to-body
    >
      <template v-if="detail">
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="操作">{{ detail.operation }}</el-descriptions-item>
          <el-descriptions-item label="模块">{{ moduleLabel(detail.module) }}</el-descriptions-item>
          <el-descriptions-item label="用户">{{ detail.username || '—' }}</el-descriptions-item>
          <el-descriptions-item label="时间">{{ detail.createTime }}</el-descriptions-item>
          <el-descriptions-item label="结果">
            <el-tag size="small" :type="detail.success === 1 ? 'success' : 'danger'" effect="plain">
              {{ detail.success === 1 ? '成功' : '失败' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="耗时">
            {{ detail.costMs != null ? `${detail.costMs} ms` : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="请求" :span="2">
            {{ [detail.method, detail.requestUri].filter(Boolean).join(' ') || '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="IP">{{ detail.ip || '—' }}</el-descriptions-item>
        </el-descriptions>

        <p class="detail-section-title">请求参数</p>
        <pre v-if="detail.requestParam" class="log-code">{{ detail.requestParam }}</pre>
        <div v-else class="detail-text placeholder">无</div>

        <template v-if="detail.errorMsg">
          <p class="detail-section-title">错误信息</p>
          <pre class="log-code log-error">{{ detail.errorMsg }}</pre>
        </template>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import { logApi } from '@/api'

const MODULE_LABELS = {
  RelicController: '藏品',
  EventController: '事件',
  TokenController: '通宝 / 零件',
  ModifierController: '环境词条',
  EditRequestController: '修改申请',
  AuthController: '登录认证',
  ProfileController: '个人中心'
}

const list = ref([])
const total = ref(0)
const loading = ref(false)
const detailVisible = ref(false)
const detail = ref(null)

const query = reactive({
  keyword: '',
  success: null,
  page: 1,
  size: 10
})

onMounted(loadList)

function moduleLabel(module) {
  return MODULE_LABELS[module] || module || '—'
}

async function loadList() {
  loading.value = true
  try {
    const { data } = await logApi.page(query)
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function reload() {
  query.page = 1
  loadList()
}

function resetQuery() {
  Object.assign(query, { keyword: '', success: null, page: 1 })
  loadList()
}

function openDetail(row) {
  detail.value = row
  detailVisible.value = true
}
</script>

<style scoped>
.log-keyword {
  width: 260px;
}

.log-table :deep(.el-table__row) {
  cursor: pointer;
}

.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}

.log-code {
  margin: 0;
  padding: 12px;
  max-height: 320px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 12px;
  line-height: 1.7;
  color: var(--wiki-text-secondary);
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid var(--wiki-border-soft);
  border-radius: 8px;
}

.log-error {
  color: #ff9a9a;
}

@media (max-width: 768px) {
  .log-keyword {
    width: 100%;
  }
}
</style>
