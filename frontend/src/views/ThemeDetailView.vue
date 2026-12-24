<template>
  <div v-loading="loading" :class="theme ? themeClassOf(theme.name) : ''">
    <template v-if="theme">
      <el-button link :icon="ArrowLeft" @click="router.push('/themes')">全部主题</el-button>

      <div class="theme-head" :class="themeClassOf(theme.name)">
        <h2 class="wiki-page-title">
          {{ theme.name }}
          <span class="theme-code">{{ theme.code }}</span>
        </h2>
        <p class="wiki-page-desc theme-description">{{ theme.description }}</p>
      </div>

      <el-tabs v-model="active" class="theme-tabs">
        <el-tab-pane v-for="module in theme.modules" :key="module.code" :name="module.code" lazy>
          <template #label>
            <span>{{ module.name }}</span>
            <el-tag v-if="module.enabled" size="small" effect="plain" class="tab-count">
              {{ module.count ?? 0 }}
            </el-tag>
          </template>

          <el-empty
            v-if="!module.enabled"
            :description="`「${module.name}」的数据尚未接入，后续版本补充`"
          />

          <template v-else>
            <RelicPool
              v-if="module.code === 'RELIC'"
              :key="`relic-${theme.id}`"
              :theme-id="theme.id"
              embedded
            />
            <EventList
              v-else-if="module.code === 'EVENT'"
              :key="`event-${theme.id}`"
              :theme-id="theme.id"
              embedded
            />
            <TokenPool
              v-else-if="module.code === 'COIN'"
              :key="`coin-${theme.id}`"
              :theme-id="theme.id"
              kind="COIN"
              embedded
            />
            <TokenPool
              v-else-if="module.code === 'PART'"
              :key="`part-${theme.id}`"
              :theme-id="theme.id"
              kind="PART"
              embedded
            />
            <ModifierView
              v-else-if="['UTOPIA', 'DYSTOPIA', 'SHISUI'].includes(module.code)"
              :key="`modifier-${module.code}-${theme.id}`"
              :theme-id="theme.id"
              :kind="module.code"
              embedded
            />
            <el-empty v-else :description="`暂不支持的模块：${module.name}`" />
          </template>
        </el-tab-pane>
      </el-tabs>
    </template>

    <el-empty v-else-if="!loading" description="主题不存在">
      <el-button type="primary" @click="router.push('/themes')">返回主题列表</el-button>
    </el-empty>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { themeApi } from '@/api'
import { themeClassOf } from '@/utils/theme'
import RelicPool from '@/views/RelicPoolView.vue'
import EventList from '@/views/EventListView.vue'
import TokenPool from '@/views/TokenPoolView.vue'
import ModifierView from '@/views/ModifierView.vue'

const route = useRoute()
const router = useRouter()

const theme = ref(null)
const loading = ref(false)
const active = ref('')

onMounted(load)
watch(() => route.params.id, load)
// 从事件详情点击藏品跳转过来时，只改 query 不换路由组件，需要同步页签
watch(
  () => route.query.module,
  (module) => {
    if (module && theme.value?.modules?.some((item) => item.code === module)) {
      active.value = module
    }
  }
)

async function load() {
  loading.value = true
  try {
    const { data } = await themeApi.detail(route.params.id)
    theme.value = data
    // 默认停在第一个已接入的模块；全部未接入时停在第一个
    const firstEnabled = data.modules.find((m) => m.enabled)
    active.value = route.query.module || (firstEnabled || data.modules[0])?.code || ''
  } catch {
    theme.value = null
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.theme-head {
  margin: 6px 0 14px;
}

.theme-code {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
  color: var(--theme-accent, var(--wiki-accent));
  background: rgba(255, 255, 255, 0.08);
  border-radius: 4px;
  padding: 2px 7px;
  vertical-align: 3px;
}

.theme-head .wiki-page-title {
  color: var(--theme-accent, var(--wiki-text));
}

.theme-description {
  white-space: pre-line;
}

.theme-tabs :deep(.el-tabs__content) {
  padding-top: 6px;
}

.tab-count {
  margin-left: 6px;
}
</style>
