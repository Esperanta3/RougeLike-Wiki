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

        <img
          v-if="theme.coverUrl"
          class="theme-cover"
          :src="theme.coverUrl"
          :alt="`${theme.name}主题图`"
        />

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
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 16px;
}

.theme-card {
  position: relative;
  isolation: isolate;
  background: var(--glass-bg);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: 1px solid transparent;
  border-radius: 16px;
  box-shadow: var(--glass-shadow);
  padding: 18px 20px;
  cursor: pointer;
  transition: transform 0.2s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.2s ease,
    background 0.2s ease;
}

.theme-card:hover {
  transform: translateY(-3px);
  background: var(--glass-bg-hover);
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.08), 0 0 36px rgba(255, 255, 255, 0.06),
    inset 0 1px 0 rgba(255, 255, 255, 0.3), inset 0 -1px 0 rgba(0, 0, 0, 0.35),
    0 20px 50px rgba(0, 0, 0, 0.55);
}

.theme-card::before {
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

.theme-card::after {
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

.theme-card > * {
  position: relative;
  z-index: 1;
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

.theme-cover {
  display: block;
  width: 100%;
  aspect-ratio: 3 / 2;
  margin: 12px 0 10px;
  object-fit: cover;
  border-radius: 10px;
  border: 1px solid var(--wiki-border-soft);
  background: rgba(255, 255, 255, 0.04);
}

.theme-desc {
  margin: 10px 0 14px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--wiki-text-secondary);
  min-height: 44px;
  white-space: pre-line;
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
