<template>
  <div>
    <h2 class="wiki-page-title">通宝</h2>
    <p class="wiki-page-desc">
      岁末的钱盒里，每一枚通宝都写着一句旧誓。按类别与稀有度筛选，点开可看完整描述与效果。
    </p>

    <div class="wiki-panel">
      <div class="wiki-filter">
        <el-select v-model="query.themeId" placeholder="全部主题" clearable @change="reload">
          <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
        </el-select>

        <el-select v-model="query.coinType" placeholder="全部类别" clearable @change="reload">
          <el-option v-for="type in coinTypes" :key="type" :label="type" :value="type" />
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
          录入通宝
        </el-button>
      </div>
    </div>

    <div v-loading="loading" class="relic-grid">
      <div
        v-for="coin in list"
        :key="coin.id"
        class="relic-card"
        :class="`rarity-${coin.rarity || 'none'}`"
        @click="openDetail(coin)"
      >
        <div class="relic-card-head">
          <span class="relic-card-name">{{ coin.name }}</span>
          <span class="rarity-tag" :class="`rarity-${coin.rarity || 'none'}`">{{ coin.rarityLabel }}</span>
        </div>

        <div class="relic-card-meta">
          <span class="coin-type-tag">{{ coin.coinType }}</span>
          <span>{{ coin.themeName }}</span>
        </div>

        <div class="relic-card-effect">{{ coin.effect || '暂无效果说明' }}</div>
      </div>
    </div>

    <el-empty v-if="!loading && list.length === 0" description="没有符合条件的通宝" />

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

    <el-drawer v-model="detailVisible" :title="detail?.name" size="460px">
      <template v-if="detail">
        <div style="display: flex; gap: 8px; align-items: center; margin-bottom: 14px; flex-wrap: wrap">
          <span class="coin-type-tag">{{ detail.coinType }}</span>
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

        <div style="margin-top: 24px; display: flex; gap: 10px">
          <el-button v-if="userStore.isLogin" type="primary" plain @click="submitEditRequest">提交修改申请</el-button>
          <el-button v-if="userStore.isAdmin" @click="openForm(detail)">编辑</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- 用户提交修改申请 -->
    <el-dialog v-model="requestVisible" title="提交修改申请" width="520px">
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
    <el-dialog v-model="formVisible" :title="form.id ? '编辑通宝' : '录入通宝'" width="540px">
      <el-form :model="form" label-width="82px">
        <el-form-item label="所属主题" required>
          <el-select v-model="form.themeId" placeholder="请选择主题" style="width: 100%">
            <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="类别" required>
          <el-radio-group v-model="form.coinType">
            <el-radio v-for="type in ['花', '厉', '衡']" :key="type" :value="type">{{ type }}</el-radio>
          </el-radio-group>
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Plus } from '@element-plus/icons-vue'
import { coinApi, editRequestApi, themeApi } from '@/api'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const themes = ref([])
const coinTypes = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  themeId: null,
  coinType: null,
  rarity: null,
  keyword: '',
  page: 1,
  size: 12
})

const detail = ref(null)
const detailVisible = ref(false)

const requestVisible = ref(false)
const requestForm = reactive({ description: '', effect: '', reason: '' })
const submitting = ref(false)

const formVisible = ref(false)
const saving = ref(false)
const form = reactive({ id: null, version: null, themeId: null, coinType: '花', name: '', rarity: null, description: '', effect: '' })

onMounted(async () => {
  const [themeRes, typeRes] = await Promise.all([themeApi.list(), coinApi.types()])
  themes.value = themeRes.data
  coinTypes.value = typeRes.data
  await loadList()
})

async function loadList() {
  loading.value = true
  try {
    const { data } = await coinApi.page(query)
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
  Object.assign(query, { themeId: null, coinType: null, rarity: null, keyword: '' })
  reload()
}

async function openDetail(coin) {
  const { data } = await coinApi.detail(coin.id)
  detail.value = data
  detailVisible.value = true
}

function submitEditRequest() {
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
      targetType: 'COIN',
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

function openForm(coin) {
  if (coin) {
    Object.assign(form, {
      id: coin.id,
      version: coin.version,
      themeId: coin.themeId,
      coinType: coin.coinType,
      name: coin.name,
      rarity: coin.rarity,
      description: coin.description,
      effect: coin.effect
    })
  } else {
    Object.assign(form, {
      id: null,
      version: null,
      themeId: query.themeId || themes.value[0]?.id || null,
      coinType: '花',
      name: '',
      rarity: null,
      description: '',
      effect: ''
    })
  }
  formVisible.value = true
}

async function save() {
  if (!form.name || !form.themeId || !form.coinType) {
    ElMessage.warning('名称、主题、类别必填')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await coinApi.update(form.id, { ...form })
      ElMessage.success('已保存')
    } else {
      await coinApi.create({ ...form })
      ElMessage.success('已录入')
    }
    formVisible.value = false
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
