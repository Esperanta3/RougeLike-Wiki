<template>
  <div>
    <h2 class="wiki-page-title">集成战略主题</h2>
    <p class="wiki-page-desc">
      先选一期主题，再进入它专属的图鉴与事件。不同主题的规则不同，数据也各自独立。
    </p>

    <div v-loading="loading" class="theme-grid">
      <div
        v-for="theme in themes"
        :key="theme.id"
        class="theme-card"
        :class="themeClassOf(theme.name)"
        @click="enter(theme)"
      >
        <div class="theme-card-head">
          <div>
            <span class="theme-code">{{ theme.code }}</span>
            <span class="theme-name">{{ theme.name }}</span>
          </div>
          <el-icon class="theme-arrow"><ArrowRight /></el-icon>
        </div>

        <p class="theme-desc">{{ theme.description }}</p>

        <div class="theme-modules">
          <span
            v-for="module in theme.modules"
            :key="module.code"
            class="module-chip"
            :class="{ disabled: !module.enabled }"
          >
            {{ module.name }}
            <template v-if="module.enabled"> · {{ module.count ?? 0 }}</template>
            <template v-else> · 待接入</template>
          </span>
        </div>
      </div>
    </div>

    <el-empty v-if="!loading && themes.length === 0" description="暂无开放中的主题" />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import { themeApi } from '@/api'
import { themeClassOf } from '@/utils/theme'

const router = useRouter()
const themes = ref([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const { data } = await themeApi.list()
    themes.value = data
  } finally {
    loading.value = false
  }
})

function enter(theme) {
  router.push({ name: 'themeDetail', params: { id: theme.id } })
}
</script>

<style scoped>
.theme-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 16px;
}

.theme-card {
  background: var(--glass-bg);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: 1px solid var(--glass-border);
  border-left: 3px solid var(--theme-accent, var(--wiki-accent));
  border-radius: 11px;
  box-shadow: var(--glass-shadow);
  padding: 18px 20px;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease, background 0.15s ease;
}

.theme-card:hover {
  transform: translateY(-3px);
  background: var(--glass-bg-hover);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.2), 0 14px 36px rgba(0, 0, 0, 0.5);
}

.theme-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.theme-code {
  display: inline-block;
  font-size: 11px;
  color: var(--theme-accent, var(--wiki-accent));
  background: rgba(255, 255, 255, 0.08);
  border-radius: 4px;
  padding: 1px 6px;
  margin-right: 8px;
  vertical-align: 2px;
}

.theme-name {
  font-size: 17px;
  font-weight: 700;
  color: var(--theme-accent, var(--wiki-text));
}

.theme-arrow {
  color: #8a929c;
}

.theme-desc {
  margin: 10px 0 14px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--wiki-text-secondary);
  min-height: 44px;
}

.theme-modules {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.module-chip {
  font-size: 12px;
  padding: 2px 9px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.08);
  color: var(--wiki-text-secondary);
}

.module-chip.disabled {
  color: #6f7780;
  background: rgba(255, 255, 255, 0.03);
}

@media (max-width: 768px) {
  .theme-grid {
    grid-template-columns: 1fr;
  }
}
</style>
