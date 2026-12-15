<template>
  <div>
    <h2 class="wiki-page-title">申请审核</h2>
    <p class="wiki-page-desc">
      通过即写入正式数据并生成一个版本快照；驳回则回退并扣减申请人贡献分。两个管理员同时操作时只有一人能成功。
    </p>

    <div class="wiki-panel">
      <el-table v-loading="loading" :data="list" empty-text="暂无待审核申请" @row-click="openDetail">
        <el-table-column prop="id" label="#" width="70" />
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
        <el-table-column prop="userNickname" label="提交人" width="130" />
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="success" plain @click.stop="approve(row)">通过</el-button>
            <el-button size="small" type="danger" plain @click.stop="reject(row)">驳回</el-button>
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
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { editRequestApi } from '@/api'
import RequestDetailDrawer from '@/components/RequestDetailDrawer.vue'

const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const drawerVisible = ref(false)
const current = ref(null)

onMounted(loadList)

async function loadList() {
  loading.value = true
  try {
    const { data } = await editRequestApi.pending({ page: page.value, size: size.value })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function openDetail(row) {
  current.value = row
  drawerVisible.value = true
}

async function approve(row) {
  const { value } = await ElMessageBox.prompt('可以补充审核意见（选填）', '通过申请', {
    confirmButtonText: '通过并写入',
    cancelButtonText: '取消',
    inputPlaceholder: '例如：已核对实机表现，采纳'
  })
  await editRequestApi.review(row.id, { approved: true, comment: value })
  ElMessage.success('已通过，数据已更新')
  drawerVisible.value = false
  await loadList()
}

async function reject(row) {
  const { value } = await ElMessageBox.prompt('请填写驳回理由，会展示给申请人', '驳回申请', {
    confirmButtonText: '驳回',
    cancelButtonText: '取消',
    inputValidator: (input) => (input && input.trim() ? true : '驳回理由不能为空')
  })
  await editRequestApi.review(row.id, { approved: false, comment: value })
  ElMessage.success('已驳回')
  drawerVisible.value = false
  await loadList()
}
</script>

<style scoped>
.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
</style>
