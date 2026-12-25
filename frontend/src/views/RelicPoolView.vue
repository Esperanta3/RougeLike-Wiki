<template>
  <div>
    <template v-if="!embedded">
      <h2 class="wiki-page-title">藏品池</h2>
      <p class="wiki-page-desc">
        按主题、稀有度、类型与效果关键词筛选全部藏品；点开卡片可看到描述、效果、价格与相关事件。
      </p>
    </template>

    <!-- 筛选栏 -->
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

        <el-select v-model="query.rarity" placeholder="全部稀有度" clearable @change="reload">
          <el-option v-for="level in ['t0', 't1', 't2', 't3']" :key="level" :label="level" :value="level" />
          <el-option label="未标注" value="NONE" />
        </el-select>

        <el-select v-model="query.relicType" placeholder="全部类型" clearable @change="reload">
          <el-option v-for="type in types" :key="type" :label="type" :value="type" />
        </el-select>

        <el-input
          v-model="query.keyword"
          placeholder="搜索名称 / 描述 / 效果"
          clearable
          :prefix-icon="Search"
          @keyup.enter="reload"
          @clear="reload"
        />

        <el-checkbox v-model="query.onlyFavorite" :disabled="!userStore.isLogin" @change="reload">
          只看我的收藏
        </el-checkbox>

        <el-button type="primary" :icon="Search" @click="reload">筛选</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-if="userStore.isAdmin" type="success" plain :icon="Plus" @click="openAdminForm()">
          录入藏品
        </el-button>
      </div>
    </div>

    <!-- 卡片列表 -->
    <div v-loading="loading" class="relic-grid">
      <div
        v-for="relic in list"
        :key="relic.id"
        class="relic-card"
        :class="[`rarity-${relic.rarity || 'none'}`, themeClassOf(relic.themeName)]"
        @click="openDetail(relic)"
      >
        <div class="relic-card-head">
          <span class="relic-card-name">{{ relic.name }}</span>
          <span class="rarity-tag" :class="`rarity-${relic.rarity || 'none'}`">{{ relic.rarityLabel }}</span>
        </div>

        <div class="relic-card-meta">
          <span v-if="relic.code">#{{ relic.code }}</span>
          <span>{{ relic.themeName }}</span>
          <span>·</span>
          <span>{{ relic.relicType }}</span>
        </div>

        <div class="relic-card-effect">
          <template v-if="relic.effect">{{ relic.effect }}</template>
          <span v-else class="placeholder">效果待补充</span>
        </div>

        <el-icon
          class="favorite-btn"
          :class="{ active: relic.favorite }"
          :title="relic.favorite ? '取消收藏' : '收藏'"
          @click.stop="toggleFavorite(relic)"
        >
          <StarFilled v-if="relic.favorite" />
          <Star v-else />
        </el-icon>
      </div>
    </div>

    <el-empty v-if="!loading && list.length === 0" description="没有符合条件的藏品" />

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[12, 24, 48]"
        layout="total, sizes, prev, pager, next"
        background
        @current-change="loadList"
        @size-change="reload"
      />
    </div>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" :title="detail?.name" :class="themeClassOf(detail?.themeName)" size="500px">
      <template v-if="detail">
        <div style="display: flex; gap: 8px; align-items: center; margin-bottom: 14px; flex-wrap: wrap">
          <span class="rarity-tag" :class="`rarity-${detail.rarity || 'none'}`">{{ detail.rarityLabel }}</span>
          <el-tag size="small" effect="plain">{{ detail.themeName }}</el-tag>
          <el-tag size="small" effect="plain" type="info">{{ detail.relicType }}</el-tag>
          <span v-if="detail.code" class="muted">编号 {{ detail.code }}</span>
          <span class="muted">v{{ detail.version }}</span>
        </div>

        <p class="detail-section-title">描述</p>
        <div v-if="detail.description" class="detail-text">{{ detail.description }}</div>
        <div v-else class="detail-text placeholder">待补充</div>

        <p class="detail-section-title">效果</p>
        <div v-if="detail.effect" class="detail-text">{{ detail.effect }}</div>
        <div v-else class="detail-text placeholder">待补充</div>

        <p class="detail-section-title">价格与交换</p>
        <div class="detail-text">
          <div class="price-list">
            <div class="price-row">
              <span class="price-label">行商价格：</span>
              <strong>{{ detail.price != null ? `${detail.price}源石锭` : '—' }}</strong>
            </div>
            <div v-if="showTradePrice" class="price-row">
              <span class="price-label">易与价格：</span>
              <strong>{{ detail.tradePrice != null ? `${detail.tradePrice}生命值` : '—' }}</strong>
            </div>
            <div class="price-row">
              <span class="price-label">失与得交换：</span>
              <strong v-if="detail.tradeable === 1">可交换</strong>
              <strong v-else-if="detail.tradeable === 0">不可交换</strong>
              <span v-else class="placeholder">待补充</span>
            </div>
          </div>
          <div v-if="detail.remark" style="margin-top: 6px">备注：{{ detail.remark }}</div>
        </div>

        <template v-if="detail.relatedEvents?.length">
          <p class="detail-section-title">出现在这些事件中</p>
          <div
            v-for="event in detail.relatedEvents"
            :key="event.eventId"
            class="option-item clickable-item"
            title="查看事件详情"
            @click="goToEvent(event)"
          >
            <div class="related-event-head">
              <span class="option-content">{{ event.eventName }}</span>
              <el-icon class="jump-icon"><ArrowRight /></el-icon>
            </div>
            <div class="option-result">
              {{ event.eventType }} · {{ floorLabel(event.floorMin, event.floorMax) }} · {{ event.acquireType }}
            </div>
          </div>
        </template>

        <div style="margin-top: 24px; display: flex; gap: 10px; flex-wrap: wrap">
          <el-button :type="detail.favorite ? 'warning' : 'default'" @click="toggleFavorite(detail)">
            {{ detail.favorite ? '取消收藏' : '收藏' }}
          </el-button>
          <el-button v-if="userStore.isLogin" type="primary" plain @click="openEditRequest">
            提交修改申请
          </el-button>
          <el-button v-if="userStore.isAdmin" @click="openAdminForm(detail)">编辑</el-button>
          <el-button @click="historyVisible = true">历史版本</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- 用户提交修改申请 -->
    <EditRequestDialog
      v-model="editRequestVisible"
      target-type="RELIC"
      :target="detail"
      :relic-types="types"
      @submitted="detailVisible = false"
    />
    <VersionHistoryDrawer
      v-model="historyVisible"
      target-type="RELIC"
      :target-id="detail?.id"
      :target-name="detail?.name"
      @rolled-back="reloadAfterRollback"
    />

    <!-- 管理员直接录入 / 编辑 -->
    <el-dialog v-model="adminFormVisible" :title="adminForm.id ? '编辑藏品' : '录入藏品'" width="600px">
      <el-form :model="adminForm" label-width="90px">
        <el-form-item label="所属主题" required>
          <el-select
            v-model="adminForm.themeId"
            placeholder="请选择主题"
            style="width: 100%"
            @change="onAdminThemeChange"
          >
            <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="adminForm.name" maxlength="64" show-word-limit />
        </el-form-item>
        <el-form-item label="编号">
          <el-input v-model="adminForm.code" placeholder="如 001 或 1" />
        </el-form-item>
        <el-form-item label="稀有度">
          <el-select v-model="adminForm.rarity" clearable placeholder="未标注" style="width: 100%">
            <el-option v-for="level in ['t0', 't1', 't2', 't3']" :key="level" :label="level" :value="level" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="adminForm.relicType" style="width: 100%" filterable allow-create default-first-option>
            <el-option v-for="type in typeOptions" :key="type" :label="type" :value="type" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="adminForm.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="效果">
          <el-input v-model="adminForm.effect" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="行商价格">
          <el-input-number v-model="adminForm.price" :min="0" :max="999" controls-position="right" />
        </el-form-item>
        <el-form-item v-if="adminShowTradePrice" label="易与价格">
          <el-input-number v-model="adminForm.tradePrice" :min="0" :max="999" controls-position="right" />
        </el-form-item>
        <el-form-item label="可否交换">
          <el-radio-group v-model="adminForm.tradeable">
            <el-radio :value="1">可交换</el-radio>
            <el-radio :value="0">不可交换</el-radio>
            <el-radio :value="null">未标注</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="adminForm.remark" maxlength="255" />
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
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Plus, Star, StarFilled, ArrowRight } from '@element-plus/icons-vue'
import { relicApi, themeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { themeClassOf, themeSupportsTradePrice } from '@/utils/theme'
import { floorLabel } from '@/utils/display'
import EditRequestDialog from '@/components/EditRequestDialog.vue'
import VersionHistoryDrawer from '@/components/VersionHistoryDrawer.vue'

const props = defineProps({
  // 传入主题 id 时只看该主题（主题页内嵌使用）
  themeId: { type: Number, default: null },
  // 内嵌模式：隐藏页面标题与主题选择器
  embedded: { type: Boolean, default: false }
})

const userStore = useUserStore()
const route = useRoute()
const router = useRouter()

function openFromQuery() {
  const relicId = route.query.relicId
  if (relicId) {
    openDetail({ id: Number(relicId) })
  }
}

const themes = ref([])
const types = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  themeId: props.themeId,
  rarity: null,
  relicType: null,
  keyword: '',
  onlyFavorite: false,
  page: 1,
  size: 12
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
  code: '',
  name: '',
  rarity: null,
  relicType: '多元奇物',
  description: '',
  effect: '',
  price: null,
  tradePrice: null,
  tradeable: null,
  remark: ''
})

const typeOptions = computed(() => (types.value.length ? types.value : ['多元奇物', '斗争之物', '巧用珍藏']))
const showTradePrice = computed(() => themeSupportsTradePrice(detail.value?.themeName))
const adminShowTradePrice = computed(() =>
  themeSupportsTradePrice(themes.value.find((theme) => theme.id === adminForm.themeId)?.name)
)

onMounted(async () => {
  const [themeRes, typeRes] = await Promise.all([themeApi.list(), relicApi.types()])
  themes.value = themeRes.data
  types.value = typeRes.data
  await loadList()
  openFromQuery()
})

watch(() => route.query.relicId, openFromQuery)

async function loadList() {
  loading.value = true
  try {
    const { data } = await relicApi.page(query)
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
  Object.assign(query, { themeId: null, rarity: null, relicType: null, keyword: '', onlyFavorite: false })
  reload()
}

async function openDetail(relic) {
  const { data } = await relicApi.detail(relic.id)
  detail.value = data
  detailVisible.value = true
}

async function reloadAfterRollback() {
  if (!detail.value?.id) {
    return
  }
  await Promise.all([loadList(), openDetail({ id: detail.value.id })])
}

// 与事件页“关联藏品”跳转对应，藏品详情中的相关事件也能跳回事件页并自动打开详情
function goToEvent(event) {
  const themeId = detail.value?.themeId
  if (!themeId || !event?.eventId) {
    return
  }
  detailVisible.value = false
  router.push({
    name: 'themeDetail',
    params: { id: themeId },
    query: { module: 'EVENT', eventId: event.eventId }
  })
}

async function toggleFavorite(relic) {
  if (!userStore.isLogin) {
    ElMessage.warning('登录后才能收藏')
    return
  }
  const { data } = await relicApi.toggleFavorite(relic.id)
  const listItem = list.value.find((item) => item.id === relic.id)
  if (listItem) {
    listItem.favorite = data
  }
  if (detail.value && detail.value.id === relic.id) {
    detail.value.favorite = data
  }
  ElMessage.success(data ? '已加入收藏' : '已取消收藏')
  if (query.onlyFavorite && !data) {
    await loadList()
  }
}

function openEditRequest() {
  editRequestVisible.value = true
}

function openAdminForm(relic) {
  if (relic) {
    Object.assign(adminForm, {
      id: relic.id,
      version: relic.version,
      themeId: relic.themeId,
      code: relic.code || '',
      name: relic.name,
      rarity: relic.rarity,
      relicType: relic.relicType,
      description: relic.description || '',
      effect: relic.effect || '',
      price: relic.price,
      tradePrice: relic.tradePrice,
      tradeable: relic.tradeable,
      remark: relic.remark || ''
    })
  } else {
    Object.assign(adminForm, {
      id: null,
      version: null,
      themeId: query.themeId || themes.value[0]?.id || null,
      code: '',
      name: '',
      rarity: null,
      relicType: '多元奇物',
      description: '',
      effect: '',
      price: null,
      tradePrice: null,
      tradeable: null,
      remark: ''
    })
  }
  adminFormVisible.value = true
}

function onAdminThemeChange(themeId) {
  if (!themeSupportsTradePrice(themes.value.find((theme) => theme.id === themeId)?.name)) {
    adminForm.tradePrice = null
  }
}

async function saveAdminForm() {
  if (!adminForm.name || !adminForm.themeId) {
    ElMessage.warning('名称与主题必填')
    return
  }
  saving.value = true
  try {
    const payload = {
      ...adminForm,
      tradePrice: adminShowTradePrice.value ? adminForm.tradePrice : null
    }
    if (adminForm.id) {
      await relicApi.update(adminForm.id, payload)
      ElMessage.success('已保存（版本 +1）')
    } else {
      await relicApi.create(payload)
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

.muted {
  font-size: 12px;
  color: var(--wiki-text-muted);
}

.price-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.price-row {
  display: flex;
  align-items: baseline;
  min-width: 0;
}

.price-label {
  flex: 0 0 6.2em;
  white-space: nowrap;
}

.clickable-item {
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.clickable-item:hover {
  border-color: var(--theme-accent, var(--wiki-accent));
  background: rgba(255, 255, 255, 0.07);
}

.related-event-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.jump-icon {
  flex: none;
  color: var(--wiki-text-muted);
  transition: transform 0.15s ease, color 0.15s ease;
}

.clickable-item:hover .jump-icon {
  color: var(--theme-accent, var(--wiki-accent));
  transform: translateX(2px);
}
</style>
