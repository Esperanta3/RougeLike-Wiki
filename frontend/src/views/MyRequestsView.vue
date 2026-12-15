<template>
  <div>
    <h2 class="wiki-page-title">我的申请</h2>
    <p class="wiki-page-desc">
      审核通过一条申请可获得 10 贡献分，积累到 50 / 200 分会自动升级头衔。被驳回扣 2 分。
    </p>

    <el-row :gutter="12">
      <el-col v-for="item in statCards" :key="item.status" :xs="8">
        <div class="wiki-panel stat-card">
          <div class="stat-value">{{ stat[item.status] ?? 0 }}</div>
          <div class="stat-label">{{ item.label }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="wiki-panel" style="margin-top: 16px">
      <el-radio-group v-model="status" @change="reload">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="PENDING">待审核</el-radio-button>
        <el-radio-button value="APPROVED">已通过</el-radio-button>
        <el-radio-button value="REJECTED">已驳回</el-radio-button>
      </el-radio-group>

      <el-table
        v-loading="loading"
        :data="list"
        style="margin-top: 14px"
        empty-text="还没有提交过申请"
        @row-click="openDetail"
      >
        <el-table-column prop="targetName" label="目标" min-width="140" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            {{ { RELIC: '藏品', EVENT: '事件', COIN: '通宝', PART: '零件', MODIFIER: '词条' }[row.targetType] || row.targetType }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            {{ { CREATE: '新增', UPDATE: '修改', DELETE: '删除' }[row.action] }}
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          background
          @current-change="loadList"
        />
      </div>
    </div>

    <RequestDetailDrawer v-model="drawerVisible" :request="current" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { editRequestApi } from '@/api'
import RequestDetailDrawer from '@/components/RequestDetailDrawer.vue'

const status = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const stat = ref({})

const drawerVisible = ref(false)
const current = ref(null)

const statCards = [
  { status: 'PENDING', label: '待审核' },
  { status: 'APPROVED', label: '已通过' },
  { status: 'REJECTED', label: '已驳回' }
]

const statusLabels = { PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回' }
const statusTypes = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }

const statusLabel = (value) => statusLabels[value] || value
const statusType = (value) => statusTypes[value] || 'info'

onMounted(loadAll)

async function loadAll() {
  await Promise.all([loadList(), loadStat()])
}

async function loadList() {
  loading.value = true
  try {
    const { data } = await editRequestApi.mine({
      status: status.value || undefined,
      page: page.value,
      size: size.value
    })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function loadStat() {
  const { data } = await editRequestApi.mineStat()
  stat.value = data
}

function reload() {
  page.value = 1
  loadList()
}

function openDetail(row) {
  current.value = row
  drawerVisible.value = true
}
</script>

<style scoped>
.stat-card {
  text-align: center;
  padding: 18px 12px;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-label {
  margin-top: 4px;
  font-size: 12px;
  color: var(--wiki-text-muted);
}

.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
</style>
