<template>
  <div>
    <div v-if="!embedded">
      <h2 class="wiki-page-title">{{ title }}</h2>
      <p class="wiki-page-desc">{{ description }}</p>
    </div>

    <div class="wiki-panel">
      <div class="wiki-filter">
        <el-input
          v-model="query.keyword"
          placeholder="搜索名称 / 描述"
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

    <div v-loading="loading" class="modifier-grid">
      <div
        v-for="item in list"
        :key="item.id"
        class="modifier-card"
        :class="themeClassOf(item.themeName)"
        @click="openDetail(item)"
      >
        <div class="modifier-head">
          <span class="modifier-name">{{ item.name }}</span>
          <span class="modifier-count">{{ item.stages?.length || 0 }} 阶段</span>
        </div>

        <div class="modifier-desc">
          <template v-if="item.description">{{ item.description }}</template>
          <span v-else class="placeholder">描述待补充</span>
        </div>

        <div v-for="stage in item.stages" :key="stage.stageOrder" class="stage-row">
          <span class="stage-name">{{ stage.stageName }}</span>
          <span class="stage-effect">
            <template v-if="stage.effect">{{ stage.effect }}</template>
            <span v-else class="placeholder">待补充</span>
          </span>
        </div>
      </div>
    </div>

    <el-empty v-if="!loading && list.length === 0" :description="`没有符合条件的${title}`" />

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[8, 16, 32]"
        layout="total, sizes, prev, pager, next"
        background
        @current-change="loadList"
        @size-change="reload"
      />
    </div>

    <el-drawer v-model="detailVisible" :title="detail?.name" :class="themeClassOf(detail?.themeName)" size="520px">
      <template v-if="detail">
        <div style="display: flex; gap: 8px; align-items: center; margin-bottom: 14px">
          <el-tag size="small" effect="plain">{{ detail.themeName }}</el-tag>
          <span class="muted">v{{ detail.version }}</span>
        </div>

        <p class="detail-section-title">描述</p>
        <div v-if="detail.description" class="detail-text">{{ detail.description }}</div>
        <div v-else class="detail-text placeholder">待补充</div>

        <p class="detail-section-title">阶段效果</p>
        <div v-if="detail.stages?.length">
          <div v-for="stage in detail.stages" :key="stage.stageOrder" class="stage-block">
            <div class="stage-title">{{ stage.stageName }}</div>
            <div v-if="stage.effect" class="detail-text">{{ stage.effect }}</div>
            <div v-else class="detail-text placeholder">待补充</div>
          </div>
        </div>
        <div v-else class="detail-text placeholder">暂无阶段效果</div>

        <div style="margin-top: 24px; display: flex; gap: 10px; flex-wrap: wrap">
          <el-button v-if="userStore.isLogin" type="primary" plain @click="openRequest">
            提交修改申请
          </el-button>
          <el-button v-if="userStore.isAdmin" @click="openForm(detail)">编辑</el-button>
          <el-button @click="historyVisible = true">历史版本</el-button>
        </div>
      </template>
    </el-drawer>

    <VersionHistoryDrawer
      v-model="historyVisible"
      target-type="MODIFIER"
      :target-id="detail?.id"
      :target-name="detail?.name"
      @rolled-back="reloadAfterRollback"
    />

    <!-- 用户提交修改申请 -->
    <el-dialog v-model="requestVisible" :title="`提交修改申请 · ${detail?.name || ''}`" width="600px">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="改动需管理员审核通过后才会写入正式数据。"
        style="margin-bottom: 14px"
      />
      <el-form label-width="70px">
        <el-form-item label="描述">
          <el-input v-model="requestForm.description" type="textarea" :rows="3" />
        </el-form-item>
        <template v-for="(stage, index) in requestForm.stages" :key="index">
          <el-form-item :label="stage.stageName">
            <el-input v-model="stage.effect" type="textarea" :rows="2" />
          </el-form-item>
        </template>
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
    <el-dialog v-model="formVisible" :title="form.id ? `编辑${title}` : `录入${title}`" width="620px">
      <el-form :model="form" label-width="82px">
        <el-form-item label="所属主题" required>
          <el-select v-model="form.themeId" placeholder="请选择主题" style="width: 100%">
            <el-option v-for="theme in themes" :key="theme.id" :label="theme.name" :value="theme.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="form.name" maxlength="64" show-word-limit />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" />
        </el-form-item>

        <el-form-item label="阶段效果">
          <div style="width: 100%">
            <div v-for="(stage, index) in form.stages" :key="index" class="stage-editor">
              <el-input v-model="stage.stageName" placeholder="阶段名" style="width: 110px; flex: none" />
              <el-input v-model="stage.effect" placeholder="该阶段效果" />
              <el-button
                :icon="Delete"
                circle
                size="small"
                :disabled="form.stages.length <= 1"
                @click="form.stages.splice(index, 1)"
              />
            </div>
            <el-button size="small" :icon="Plus" @click="addStage">添加阶段</el-button>
          </div>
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
import { Search, Plus, Delete } from '@element-plus/icons-vue'
import { editRequestApi, modifierApi, themeApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { themeClassOf } from '@/utils/theme'
import VersionHistoryDrawer from '@/components/VersionHistoryDrawer.vue'

const props = defineProps({
  // UTOPIA / DYSTOPIA / SHISUI
  kind: { type: String, required: true },
  themeId: { type: Number, default: null },
  embedded: { type: Boolean, default: false }
})

const userStore = useUserStore()

const KIND_TITLES = { UTOPIA: '乌托邦', DYSTOPIA: '实托邦', SHISUI: '岁时' }
const KIND_DEFAULTS = {
  UTOPIA: ['效果'],
  DYSTOPIA: ['早期', '中期', '晚期'],
  SHISUI: ['朦胧', '真切', '入髓', '醒觉']
}
const KIND_DESCRIPTIONS = {
  UTOPIA: '乌托邦是黑流树海中浮现的幻景，每条都有一个描述与一项效果。',
  DYSTOPIA: '实托邦的效果会随阶段推进（早期 / 中期 / 晚期）而变化。',
  SHISUI: '岁时分为朦胧、真切、入髓、醒觉四重，影响会逐步显现。'
}

const title = computed(() => KIND_TITLES[props.kind] || props.kind)
const description = computed(() => KIND_DESCRIPTIONS[props.kind] || '')

const themes = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  themeId: props.themeId,
  kind: props.kind,
  keyword: '',
  page: 1,
  size: 8
})

const detail = ref(null)
const detailVisible = ref(false)
const historyVisible = ref(false)

const requestVisible = ref(false)
const requestForm = reactive({ description: '', stages: [], reason: '' })
const submitting = ref(false)

const formVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: null,
  version: null,
  themeId: null,
  kind: props.kind,
  name: '',
  description: '',
  stages: []
})

onMounted(async () => {
  if (!props.themeId) {
    const themeRes = await themeApi.list()
    themes.value = themeRes.data
  }
  await loadList()
})

watch(
  () => props.kind,
  async (kind) => {
    query.kind = kind
    query.page = 1
    await loadList()
  }
)

async function loadList() {
  loading.value = true
  try {
    const { data } = await modifierApi.page({ ...query, kind: props.kind, themeId: props.themeId })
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
  query.keyword = ''
  reload()
}

async function openDetail(item) {
  const { data } = await modifierApi.detail(item.id)
  detail.value = data
  detailVisible.value = true
}

async function reloadAfterRollback() {
  if (!detail.value?.id) {
    return
  }
  await Promise.all([loadList(), openDetail({ id: detail.value.id })])
}

function defaultStages() {
  return (KIND_DEFAULTS[props.kind] || ['效果']).map((name) => ({ stageName: name, effect: '' }))
}

function openRequest() {
  requestForm.description = detail.value.description || ''
  requestForm.stages = (detail.value.stages || []).map((s) => ({
    stageName: s.stageName,
    effect: s.effect || ''
  }))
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
      targetType: 'MODIFIER',
      targetId: detail.value.id,
      action: 'UPDATE',
      after: {
        description: requestForm.description,
        stages: requestForm.stages.map((s, i) => ({
          stageOrder: i + 1,
          stageName: s.stageName,
          effect: s.effect
        }))
      },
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
      name: item.name,
      description: item.description || '',
      stages: (item.stages || []).map((s) => ({
        stageName: s.stageName,
        effect: s.effect || ''
      }))
    })
  } else {
    Object.assign(form, {
      id: null,
      version: null,
      themeId: props.themeId || themes.value[0]?.id || null,
      kind: props.kind,
      name: '',
      description: '',
      stages: defaultStages()
    })
  }
  formVisible.value = true
}

function addStage() {
  form.stages.push({ stageName: '', effect: '' })
}

async function save() {
  if (!form.name || !form.themeId) {
    ElMessage.warning('名称与主题必填')
    return
  }
  if (form.stages.some((s) => !s.stageName.trim())) {
    ElMessage.warning('阶段名称不能为空')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await modifierApi.update(form.id, { ...form })
      ElMessage.success('已保存')
    } else {
      await modifierApi.create({ ...form })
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
.modifier-grid {
  display: grid;
  /* auto-fit 会折叠空轨道，最后一行不足一整行时卡片自动拉宽补齐 */
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
  gap: 14px;
  margin-top: 16px;
}

.modifier-card {
  position: relative;
  isolation: isolate;
  background: var(--glass-bg);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: 1px solid transparent;
  border-radius: 16px;
  box-shadow: var(--glass-shadow);
  padding: 14px 16px;
  cursor: pointer;
  transition: transform 0.2s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.2s ease,
    background 0.2s ease;
}

.modifier-card:hover {
  transform: translateY(-3px);
  background: var(--glass-bg-hover);
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.08), 0 0 36px rgba(255, 255, 255, 0.06),
    inset 0 1px 0 rgba(255, 255, 255, 0.3), inset 0 -1px 0 rgba(0, 0, 0, 0.35),
    0 20px 50px rgba(0, 0, 0, 0.55);
}

.modifier-card::before {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  padding: 1px;
  background: linear-gradient(
    145deg,
    rgba(255, 255, 255, 0.55) 0%,
    rgba(255, 255, 255, 0.07) 30%,
    rgba(255, 255, 255, 0) 62%,
    rgba(255, 255, 255, 0.28) 100%
  );
  -webkit-mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
  -webkit-mask-composite: xor;
  mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
  mask-composite: exclude;
  pointer-events: none;
  opacity: 0.85;
  z-index: 2;
}

.modifier-card::after {
  content: '';
  position: absolute;
  inset: -2px;
  border-radius: inherit;
  background:
    radial-gradient(120% 80% at 18% 0%, rgba(255, 255, 255, 0.16), transparent 55%),
    radial-gradient(90% 70% at 100% 100%, rgba(255, 255, 255, 0.06), transparent 60%);
  filter: blur(10px);
  opacity: 0.6;
  pointer-events: none;
  z-index: 0;
}

.modifier-card > * {
  position: relative;
  z-index: 1;
}

.modifier-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.modifier-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--theme-accent, var(--wiki-text));
}

.modifier-count {
  font-size: 12px;
  color: var(--wiki-text-muted);
  white-space: nowrap;
}

.modifier-desc {
  margin: 8px 0 10px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--wiki-text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.stage-row {
  display: flex;
  gap: 8px;
  font-size: 12px;
  line-height: 1.6;
  margin-top: 5px;
}

.stage-name {
  flex: none;
  color: var(--theme-accent, var(--wiki-accent));
  background: rgba(255, 255, 255, 0.08);
  border-radius: 4px;
  padding: 0 6px;
  height: fit-content;
}

.stage-effect {
  color: var(--wiki-text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.stage-block {
  border: 1px solid var(--wiki-border);
  border-radius: 6px;
  padding: 10px 12px;
  margin-bottom: 10px;
  background: rgba(255, 255, 255, 0.04);
}

.stage-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--theme-accent, var(--wiki-accent));
  margin-bottom: 6px;
}

.stage-editor {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
  align-items: center;
}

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
