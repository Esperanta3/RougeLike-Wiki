<template>
  <div>
    <template v-if="!embedded">
      <h2 class="wiki-page-title">{{ title }}</h2>
      <p class="wiki-page-desc">{{ description }}</p>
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

        <el-select v-model="query.category" :placeholder="categoryLabel" clearable @change="reload">
          <el-option v-for="item in categories" :key="item" :label="item" :value="item" />
        </el-select>

        <el-select v-model="query.rarity" placeholder="全部稀有度" clearable @change="reload">
          <el-option v-for="level in ['t0', 't1', 't2', 't3']" :key="level" :label="level" :value="level" />
          <el-option label="未标注" value="NONE" />
        </el-select>

        <el-input
          v-model="query.keyword"
          placeholder="搜索名称 / 描述 / 效果"
          clearable
          :prefix-icon="Search"
          @keyup.enter="reload"
          @clear="reload"
        />

        <el-button type="primary" :icon="Search" @click="reload">筛选</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-if="userStore.isAdmin" type="success" plain :icon="Plus" @click="openForm()">
          录入{{ title }}
        </el-button>
      </div>
    </div>

    <div v-loading="loading" class="relic-grid">
      <div
        v-for="item in list"
        :key="item.id"
        class="relic-card"
        :class="[`rarity-${item.rarity || 'none'}`, themeClassOf(item.themeName)]"
        @click="openDetail(item)"
      >
        <div class="relic-card-head">
          <span class="relic-card-name">{{ item.name }}</span>
          <span class="rarity-tag" :class="`rarity-${item.rarity || 'none'}`">{{ item.rarityLabel }}</span>
        </div>

        <div class="relic-card-meta">
          <span class="token-category-tag">{{ item.category }}</span>
          <span>{{ item.themeName }}</span>
        </div>

        <div class="relic-card-effect">
          <template v-if="item.effect">{{ item.effect }}</template>
          <span v-else class="placeholder">效果待补充</span>
        </div>
      </div>
    </div>

    <el-empty v-if="!loading && list.length === 0" :description="`没有符合条件的${title}`" />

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

    <el-drawer v-model="detailVisible" :title="detail?.name" :class="themeClassOf(detail?.themeName)" size="460px">
      <template v-if="detail">
        <div style="display: flex; gap: 8px; align-items: center; margin-bottom: 14px; flex-wrap: wrap">
          <span class="token-category-tag">{{ detail.category }}</span>
          <span class="rarity-tag" :class="`rarity-${detail.rarity || 'none'}`">{{ detail.rarityLabel }}</span>
          <el-tag size="small" effect="plain">{{ detail.themeName }}</el-tag>
          <span class="muted">v{{ detail.version }}</span>
        </div>

        <p class="detail-section-title">描述</p>
        <div v-if="detail.description" class="detail-text">{{ detail.description }}</div>
        <div v-else class="detail-text placeholder">待补充</div>

        <p class="detail-section-title">效果</p>
        <div v-if="detail.effect" class="detail-text">{{ detail.effect }}</div>
        <div v-else class="detail-text placeholder">待补充</div>

        <div style="margin-top: 24px; display: flex; gap: 10px; flex-wrap: wrap">
          <el-button v-if="userStore.isLogin" type="primary" plain @click="openRequest">提交修改申请</el-button>
          <el-button v-if="userStore.isAdmin" @click="openForm(detail)">编辑</el-button>
          <el-button @click="historyVisible = true">历史版本</el-button>
        </div>
      </template>
    </el-drawer>

    <VersionHistoryDrawer
      v-model="historyVisible"
      :target-type="props.kind"
      :target-id="detail?.id"
      :target-name="detail?.name"
      @rolled-back="reloadAfterRollback"
    />

    <!-- 用户提交修改申请 -->
    <el-dialog v-model="requestVisible" :title="`提交修改申请 · ${detail?.name || ''}`" width="520px">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="改动需管理员审核通过后才会写入正式数据。"
        style="margin-bottom: 14px"
      />
      <el-form :model="requestForm" label-width="70px">
        <el-form-item label="描述">
          <el-input v-model="requestForm.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="效果">
          <el-input v-model="requestForm.effect" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="修改理由">
          <el-input v-model="requestForm.reason" type="textarea" :rows="2" placeholder="说明依据" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="requestVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doSubmit">提交审核</el-button>
      </template>
    </el-dialog>

    <!-- 管理员录入 / 编辑 -->
    <el-dialog v-model="formVisible" :title="form.id ? `编辑${title}` : `录入${title}`" width="540px">
      <el-form :model="form" label-width="82px">
        <el-form-item label="所属主题" required>
          <el-select v-model="form.themeId" placeholder="请选择主题" style="width: 100%">
            <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="categoryLabel" required>
          <el-select v-model="form.category" style="width: 100%" filterable allow-create default-first-option>
            <el-option v-for="item in categories" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="form.name" maxlength="64" show-word-limit />
        </el-form-item>
        <el-form-item label="稀有度">
          <el-select v-model="form.rarity" clearable placeholder="未标注" style="width: 100%">
            <el-option v-for="level in ['t0', 't1', 't2', 't3']" :key="level" :label="level" :value="level" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="效果">
          <el-input v-model="form.effect" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Plus } from '@element-plus/icons-vue'
import { editRequestApi, themeApi, tokenApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { themeClassOf } from '@/utils/theme'
import VersionHistoryDrawer from '@/components/VersionHistoryDrawer.vue'

const props = defineProps({
  kind: { type: String, required: true },
  // 传入主题 id 时只看该主题（主题页内嵌使用）
  themeId: { type: Number, default: null },
  // 内嵌模式：隐藏页面标题与主题选择器
  embedded: { type: Boolean, default: false }
})

const userStore = useUserStore()

const title = computed(() => (props.kind === 'COIN' ? '通宝' : '零件'))
const categoryLabel = computed(() => (props.kind === 'COIN' ? '通宝类别' : '零件种类'))
const description = computed(() =>
  props.kind === 'COIN'
    ? '岁末钱盒里的旧誓。按类别与稀有度筛选，点开可看完整描述与效果。'
    : '黑流树海里的残余之物。自然物、加工品与概念体，构成每一次节点行动的筹码。'
)

const themes = ref([])
const categories = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  kind: props.kind,
  themeId: props.themeId,
  category: null,
  rarity: null,
  keyword: '',
  page: 1,
  size: 12
})

const detail = ref(null)
const detailVisible = ref(false)
const historyVisible = ref(false)

const requestVisible = ref(false)
const requestForm = reactive({ description: '', effect: '', reason: '' })
const submitting = ref(false)

const formVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: null,
  version: null,
  themeId: null,
  kind: props.kind,
  category: '',
  name: '',
  rarity: null,
  description: '',
  effect: ''
})

onMounted(async () => {
  const themeRes = await themeApi.list()
  themes.value = themeRes.data
  await loadCategories()
  await loadList()
})

// /coins 与 /parts 复用同一个组件，切换路由时要重新拉数据
watch(
  () => props.kind,
  async (kind) => {
    query.kind = kind
    form.kind = kind
    query.category = null
    query.page = 1
    await loadCategories()
    await loadList()
  }
)

async function loadCategories() {
  const { data } = await tokenApi.categories(props.kind)
  categories.value = data
}

async function loadList() {
  loading.value = true
  try {
    const { data } = await tokenApi.page({ ...query, kind: props.kind })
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
  Object.assign(query, { themeId: null, category: null, rarity: null, keyword: '' })
  reload()
}

async function openDetail(item) {
  const { data } = await tokenApi.detail(item.id)
  detail.value = data
  detailVisible.value = true
}

async function reloadAfterRollback() {
  if (!detail.value?.id) {
    return
  }
  await Promise.all([loadList(), openDetail({ id: detail.value.id })])
}

function openRequest() {
  requestForm.description = detail.value.description || ''
  requestForm.effect = detail.value.effect || ''
  requestForm.reason = ''
  requestVisible.value = true
}

async function doSubmit() {
  if (!requestForm.reason.trim()) {
    ElMessage.warning('请填写修改理由')
    return
  }
  submitting.value = true
  try {
    await editRequestApi.submit({
      targetType: props.kind,
      targetId: detail.value.id,
      action: 'UPDATE',
      after: { description: requestForm.description, effect: requestForm.effect },
      reason: requestForm.reason
    })
    ElMessage.success('已提交，等待管理员审核')
    requestVisible.value = false
  } finally {
    submitting.value = false
  }
}

function openForm(item) {
  if (item) {
    Object.assign(form, {
      id: item.id,
      version: item.version,
      themeId: item.themeId,
      kind: item.kind,
      category: item.category,
      name: item.name,
      rarity: item.rarity,
      description: item.description,
      effect: item.effect
    })
  } else {
    const theme = themes.value.find((t) => t.name.includes(props.kind === 'COIN' ? '界园' : '黑流'))
    Object.assign(form, {
      id: null,
      version: null,
      themeId: theme?.id || themes.value[0]?.id || null,
      kind: props.kind,
      category: categories.value[0] || '',
      name: '',
      rarity: null,
      description: '',
      effect: ''
    })
  }
  formVisible.value = true
}

async function save() {
  if (!form.name || !form.themeId || !form.category) {
    ElMessage.warning('名称、主题、类别必填')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await tokenApi.update(form.id, { ...form })
      ElMessage.success('已保存')
    } else {
      await tokenApi.create({ ...form })
      ElMessage.success('已录入')
    }
    formVisible.value = false
    detailVisible.value = false
    await loadCategories()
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
