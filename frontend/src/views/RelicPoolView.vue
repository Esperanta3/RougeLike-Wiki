<template>
  <div>
    <h2 class="wiki-page-title">藏品池</h2>
    <p class="wiki-page-desc">
      按主题、稀有度、类型与效果关键词筛选全部藏品；点开卡片可看到它出现在哪些事件里。
    </p>

    <!-- 筛选栏 -->
    <div class="wiki-panel">
      <div class="wiki-filter">
        <el-select v-model="query.themeId" placeholder="全部主题" clearable @change="reload">
          <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
        </el-select>

        <el-select v-model="query.rarity" placeholder="全部稀有度" clearable @change="reload">
          <el-option label="普通" :value="1" />
          <el-option label="稀有" :value="2" />
          <el-option label="超稀有" :value="3" />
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
        :class="`rarity-${relic.rarity}`"
        @click="openDetail(relic)"
      >
        <div class="relic-card-head">
          <span class="relic-card-name">{{ relic.name }}</span>
          <span class="rarity-tag" :class="`rarity-${relic.rarity}`">{{ relic.rarityLabel }}</span>
        </div>

        <div class="relic-card-meta">
          <span>{{ relic.themeName }}</span>
          <span>·</span>
          <span>{{ relic.relicType }}</span>
        </div>

        <div class="relic-card-effect">{{ relic.effect || relic.description }}</div>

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
    <el-drawer v-model="detailVisible" :title="detail?.name" size="480px">
      <template v-if="detail">
        <div style="display: flex; gap: 8px; align-items: center; margin-bottom: 12px">
          <span class="rarity-tag" :class="`rarity-${detail.rarity}`">{{ detail.rarityLabel }}</span>
          <el-tag size="small" effect="plain">{{ detail.themeName }}</el-tag>
          <el-tag size="small" effect="plain" type="info">{{ detail.relicType }}</el-tag>
          <span class="muted">v{{ detail.version }}</span>
        </div>

        <p class="detail-section-title">藏品描述</p>
        <div class="detail-text">{{ detail.description || '暂无描述' }}</div>

        <p class="detail-section-title">效果</p>
        <div class="detail-text">{{ detail.effect || '暂无效果说明' }}</div>

        <p class="detail-section-title">出处</p>
        <div class="detail-text">{{ detail.source || '未知' }}</div>

        <template v-if="detail.relatedEvents?.length">
          <p class="detail-section-title">出现在这些事件中</p>
          <div v-for="event in detail.relatedEvents" :key="event.eventId" class="option-item">
            <div class="option-content">{{ event.eventName }}</div>
            <div class="option-result">
              {{ event.eventType }} · 第 {{ event.floorMin }}-{{ event.floorMax }} 层 · {{ event.acquireType }}
            </div>
          </div>
        </template>

        <div style="margin-top: 24px; display: flex; gap: 10px">
          <el-button :type="detail.favorite ? 'warning' : 'default'" @click="toggleFavorite(detail)">
            {{ detail.favorite ? '取消收藏' : '收藏' }}
          </el-button>
          <el-button v-if="userStore.isLogin" type="primary" plain @click="openEditRequest">
            提交修改申请
          </el-button>
          <el-button v-if="userStore.isAdmin" @click="openAdminForm(detail)">编辑</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- 用户提交修改申请 -->
    <EditRequestDialog
      v-model="editRequestVisible"
      target-type="RELIC"
      :target="detail"
      @submitted="detailVisible = false"
    />

    <!-- 管理员直接录入 / 编辑 -->
    <el-dialog v-model="adminFormVisible" :title="adminForm.id ? '编辑藏品' : '录入藏品'" width="560px">
      <el-form :model="adminForm" label-width="82px">
        <el-form-item label="所属主题" required>
          <el-select v-model="adminForm.themeId" placeholder="请选择主题" style="width: 100%">
            <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="adminForm.name" maxlength="64" show-word-limit />
        </el-form-item>
        <el-form-item label="稀有度" required>
          <el-radio-group v-model="adminForm.rarity">
            <el-radio :value="1">普通</el-radio>
            <el-radio :value="2">稀有</el-radio>
            <el-radio :value="3">超稀有</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="adminForm.relicType" style="width: 100%">
            <el-option v-for="type in ['职业', '战术', '结局', '特殊', '消耗品']" :key="type" :label="type" :value="type" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="adminForm.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="效果">
          <el-input v-model="adminForm.effect" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="出处">
          <el-input v-model="adminForm.source" />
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Plus, Star, StarFilled } from '@element-plus/icons-vue'
import { relicApi, themeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import EditRequestDialog from '@/components/EditRequestDialog.vue'

const userStore = useUserStore()

const themes = ref([])
const types = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  themeId: null,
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

const adminFormVisible = ref(false)
const saving = ref(false)
const adminForm = reactive({
  id: null,
  version: null,
  themeId: null,
  name: '',
  rarity: 1,
  relicType: '战术',
  description: '',
  effect: '',
  source: ''
})

onMounted(async () => {
  const [themeRes, typeRes] = await Promise.all([themeApi.list(), relicApi.types()])
  themes.value = themeRes.data
  types.value = typeRes.data
  await loadList()
})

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

async function toggleFavorite(relic) {
  if (!userStore.isLogin) {
    ElMessage.warning('登录后才能收藏')
    return
  }
  const { data } = await relicApi.toggleFavorite(relic.id)
  relic.favorite = data
  if (detail.value && detail.value.id === relic.id) {
    detail.value.favorite = data
  }
  ElMessage.success(data ? '已加入收藏' : '已取消收藏')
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
      name: relic.name,
      rarity: relic.rarity,
      relicType: relic.relicType,
      description: relic.description,
      effect: relic.effect,
      source: relic.source
    })
  } else {
    Object.assign(adminForm, {
      id: null,
      version: null,
      themeId: query.themeId || themes.value[0]?.id || null,
      name: '',
      rarity: 1,
      relicType: '战术',
      description: '',
      effect: '',
      source: ''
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
      await relicApi.update(adminForm.id, { ...adminForm })
      ElMessage.success('已保存（版本 +1）')
    } else {
      await relicApi.create({ ...adminForm })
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
</style>
