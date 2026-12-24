<template>
  <div>
    <template v-if="!embedded">
      <h2 class="wiki-page-title">事件节点</h2>
      <p class="wiki-page-desc">按主题、类型与出现层数查找事件，点开可看到全部选项与可能获得的藏品。</p>
    </template>

    <div class="wiki-panel">
      <div class="wiki-filter">
        <el-select
          v-if="!embedded"
          v-model="query.themeId"
          placeholder="全部主题"
          clearable
          @change="reload"
        >
          <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
        </el-select>

        <el-select v-model="query.eventType" placeholder="全部类型" clearable @change="reload">
          <el-option v-for="type in types" :key="type" :label="type" :value="type" />
        </el-select>

        <el-select v-model="query.floor" placeholder="出现层数" clearable @change="reload">
          <el-option v-for="n in 8" :key="n" :label="`第 ${n} 层`" :value="n" />
          <el-option label="岁兽残识" :value="0" />
        </el-select>

        <el-input
          v-model="query.keyword"
          placeholder="搜索事件名称 / 描述"
          clearable
          :prefix-icon="Search"
          @keyup.enter="reload"
          @clear="reload"
        />

        <el-button type="primary" :icon="Search" @click="reload">筛选</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-if="userStore.isAdmin" type="success" plain :icon="Plus" @click="openAdminForm()">
          录入事件
        </el-button>
      </div>
    </div>

    <div v-loading="loading" class="wiki-panel" style="margin-top: 16px">
      <div v-for="event in list" :key="event.id" class="event-item" :class="themeClassOf(event.themeName)" @click="openDetail(event)">
        <div style="flex: 1">
          <div class="event-name">{{ event.name }}</div>
          <div class="event-desc">{{ event.description }}</div>
          <div class="event-meta">
            <el-tag size="small" effect="plain">{{ event.themeName }}</el-tag>
            <el-tag size="small" effect="plain" type="success">{{ event.eventType }}</el-tag>
            <el-tag size="small" effect="plain" type="info">
              {{ floorLabel(event.floorMin, event.floorMax) }}
            </el-tag>
          </div>
        </div>
        <el-icon style="align-self: center; color: #8a929c"><ArrowRight /></el-icon>
      </div>

      <el-empty v-if="!loading && list.length === 0" description="没有符合条件的事件" />
    </div>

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

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" :title="detail?.name" :class="themeClassOf(detail?.themeName)" size="520px">
      <template v-if="detail">
        <div style="display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap">
          <el-tag size="small" effect="plain">{{ detail.themeName }}</el-tag>
          <el-tag size="small" effect="plain" type="success">{{ detail.eventType }}</el-tag>
          <el-tag size="small" effect="plain" type="info">
            {{ floorLabel(detail.floorMin, detail.floorMax) }}
          </el-tag>
          <el-tag size="small" effect="plain" :type="detail.repeatable === 1 ? 'warning' : 'info'">
            {{ repeatLabel(detail.repeatable) }}
          </el-tag>
          <span class="muted">v{{ detail.version }}</span>
        </div>

        <p class="detail-section-title">剧情描述</p>
        <div class="detail-text">{{ detail.description }}</div>

        <p class="detail-section-title">选项</p>
        <div v-if="detail.options?.length">
          <div v-for="option in detail.options" :key="option.id" class="option-item">
            <div class="option-content">{{ option.optionOrder }}. {{ option.content }}</div>
            <div v-if="option.resultText" class="option-result">{{ option.resultText }}</div>
            <div v-if="option.requirement" class="option-req">前置：{{ option.requirement }}</div>
          </div>
        </div>
        <div v-else class="detail-text muted-text">暂无选项记录</div>

        <p class="detail-section-title">可能获得的藏品</p>
        <div v-if="detail.relics?.length">
          <div
            v-for="relic in detail.relics"
            :key="relic.relicId"
            class="option-item clickable-item"
            @click="goToRelic(relic.relicId)"
          >
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span class="option-content">{{ relic.name }}</span>
              <span style="display: flex; align-items: center; gap: 6px">
                <span class="rarity-tag" :class="`rarity-${relic.rarity || 'none'}`">{{ relic.rarityLabel }}</span>
                <el-icon class="jump-icon"><ArrowRight /></el-icon>
              </span>
            </div>
            <div class="option-result">
              {{ relic.acquireType }}
              <template v-if="relic.probability != null"> · 概率 {{ relic.probability }}%</template>
              <template v-if="relic.conditionText"> · {{ relic.conditionText }}</template>
            </div>
          </div>
        </div>
        <div v-else class="detail-text muted-text">该事件暂无关联藏品</div>

        <div style="margin-top: 24px; display: flex; gap: 10px; flex-wrap: wrap">
          <el-button v-if="userStore.isLogin" type="primary" plain @click="editRequestVisible = true">
            提交修改申请
          </el-button>
          <el-button v-if="userStore.isAdmin" @click="openAdminForm(detail)">编辑</el-button>
          <el-button @click="historyVisible = true">历史版本</el-button>
        </div>
      </template>
    </el-drawer>

    <EditRequestDialog
      v-model="editRequestVisible"
      target-type="EVENT"
      :target="detail"
      @submitted="detailVisible = false"
    />
    <VersionHistoryDrawer
      v-model="historyVisible"
      target-type="EVENT"
      :target-id="detail?.id"
      :target-name="detail?.name"
      @rolled-back="reloadAfterRollback"
    />

    <!-- 管理员录入 -->
    <el-dialog v-model="adminFormVisible" :title="adminForm.id ? '编辑事件' : '录入事件'" width="560px">
      <el-form :model="adminForm" label-width="82px">
        <el-form-item label="所属主题" required>
          <el-select v-model="adminForm.themeId" placeholder="请选择主题" style="width: 100%">
            <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="事件名称" required>
          <el-input v-model="adminForm.name" maxlength="64" show-word-limit />
        </el-form-item>
        <el-form-item label="事件类型">
          <el-select v-model="adminForm.eventType" style="width: 100%">
            <el-option v-for="type in ['作战', '不期而遇', '安全屋', '诡意行商', '命运所指', '传说']" :key="type" :label="type" :value="type" />
          </el-select>
        </el-form-item>
        <el-form-item label="出现层数">
          <div style="display: flex; gap: 8px; align-items: center">
            <el-input-number v-model="adminForm.floorMin" :min="0" :max="12" controls-position="right" />
            <span>至</span>
            <el-input-number v-model="adminForm.floorMax" :min="0" :max="12" controls-position="right" />
          </div>
        </el-form-item>
        <el-form-item label="剧情描述">
          <el-input v-model="adminForm.description" type="textarea" :rows="4" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adminFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAdminForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Plus, ArrowRight } from '@element-plus/icons-vue'
import { eventApi, themeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { themeClassOf } from '@/utils/theme'
import { floorLabel } from '@/utils/display'
import EditRequestDialog from '@/components/EditRequestDialog.vue'
import VersionHistoryDrawer from '@/components/VersionHistoryDrawer.vue'

const props = defineProps({
  // 传入主题 id 时只看该主题（主题页内嵌使用）
  themeId: { type: Number, default: null },
  embedded: { type: Boolean, default: false }
})

const userStore = useUserStore()
const route = useRoute()
const router = useRouter()

function goToRelic(relicId) {
  if (!detail.value?.themeId) {
    return
  }
  detailVisible.value = false
  router.push({
    name: 'themeDetail',
    params: { id: detail.value.themeId },
    query: { module: 'RELIC', relicId }
  })
}

function repeatLabel(value) {
  if (value === 1) {
    return '可重复出现'
  }
  if (value === 0) {
    return '不可重复'
  }
  return '重复情况待补充'
}

const themes = ref([])
const types = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  themeId: props.themeId,
  eventType: null,
  floor: null,
  keyword: '',
  page: 1,
  size: 10
})

const detail = ref(null)
const detailVisible = ref(false)
const editRequestVisible = ref(false)
const historyVisible = ref(false)

const adminFormVisible = ref(false)
const saving = ref(false)
const adminForm = reactive({
  id: null,
  version: null,
  themeId: null,
  name: '',
  eventType: '不期而遇',
  floorMin: 1,
  floorMax: 1,
  description: ''
})

onMounted(async () => {
  const [themeRes, typeRes] = await Promise.all([themeApi.list(), eventApi.types()])
  themes.value = themeRes.data
  types.value = typeRes.data
  await loadList()
  openFromQuery()
})

// 从藏品详情点击相关事件跳转过来时，自动打开对应事件详情
function openFromQuery() {
  const eventId = route.query.eventId
  if (eventId) {
    openDetail({ id: Number(eventId) })
  }
}

watch(() => route.query.eventId, openFromQuery)

async function loadList() {
  loading.value = true
  try {
    const { data } = await eventApi.page(query)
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
  Object.assign(query, { themeId: null, eventType: null, floor: null, keyword: '' })
  reload()
}

async function openDetail(event) {
  const { data } = await eventApi.detail(event.id)
  detail.value = data
  detailVisible.value = true
}

async function reloadAfterRollback() {
  if (!detail.value?.id) {
    return
  }
  await Promise.all([loadList(), openDetail({ id: detail.value.id })])
}

function openAdminForm(event) {
  if (event) {
    Object.assign(adminForm, {
      id: event.id,
      version: event.version,
      themeId: event.themeId,
      name: event.name,
      eventType: event.eventType,
      floorMin: event.floorMin,
      floorMax: event.floorMax,
      description: event.description
    })
  } else {
    Object.assign(adminForm, {
      id: null,
      version: null,
      themeId: query.themeId || themes.value[0]?.id || null,
      name: '',
      eventType: '不期而遇',
      floorMin: 1,
      floorMax: 1,
      description: ''
    })
  }
  adminFormVisible.value = true
}

async function saveAdminForm() {
  if (!adminForm.name || !adminForm.themeId) {
    ElMessage.warning('名称与主题必填')
    return
  }
  saving.value = true
  try {
    if (adminForm.id) {
      await eventApi.update(adminForm.id, { ...adminForm })
      ElMessage.success('已保存')
    } else {
      await eventApi.create({ ...adminForm })
      ElMessage.success('已录入')
    }
    adminFormVisible.value = false
    detailVisible.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.pager {
  margin-top: 18px;
  display: flex;
  justify-content: flex-end;
}

.clickable-item {
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.clickable-item:hover {
  border-color: var(--theme-accent, var(--wiki-accent));
  background: rgba(255, 255, 255, 0.07);
}

.jump-icon {
  color: var(--wiki-text-muted);
  transition: transform 0.15s ease, color 0.15s ease;
}

.clickable-item:hover .jump-icon {
  color: var(--theme-accent, var(--wiki-accent));
  transform: translateX(2px);
}

.muted {
  font-size: 12px;
  color: var(--wiki-text-muted);
}

.muted-text {
  color: var(--wiki-text-muted);
}
</style>
