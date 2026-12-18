<template>
  <el-container class="wiki-layout">
    <el-aside :width="collapsed ? '64px' : '208px'" class="wiki-aside">
      <div class="wiki-logo" :class="{ collapsed }">
        <template v-if="!collapsed">
          <span>集成战略</span>
          <small>WIKI</small>
        </template>
        <span v-else class="logo-mark">IS</span>
      </div>

      <el-menu
        :default-active="route.path"
        router
        class="wiki-menu"
        :collapse="collapsed"
        :collapse-transition="false"
        background-color="transparent"
        text-color="#c9cdd6"
        active-text-color="#ffffff"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>
            <span>{{ item.title }}</span>
          </template>
        </el-menu-item>
      </el-menu>

      <div v-if="!collapsed" class="aside-footer">
        <span>数据由玩家共同维护</span>
      </div>
    </el-aside>

    <el-container>
      <el-header class="wiki-header">
        <div class="wiki-header-left">
          <el-button
            text
            class="collapse-btn"
            :icon="collapsed ? Expand : Fold"
            :title="collapsed ? '展开侧边栏' : '收起侧边栏'"
            @click="toggleCollapse"
          />
          <div class="wiki-header-title">{{ route.meta.title || '集成战略 Wiki' }}</div>
        </div>

        <div class="wiki-header-user">
          <template v-if="userStore.isLogin">
            <el-tag size="small" :type="userStore.isAdmin ? 'danger' : 'info'" effect="plain" class="role-tag">
              {{ userStore.isAdmin ? '管理员' : '记录员' }}
            </el-tag>
            <span>{{ userStore.displayName }}</span>
            <el-dropdown trigger="click" @command="onCommand">
              <el-button text :icon="ArrowDown" size="small" />
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <el-button v-else type="primary" link @click="router.push('/login')">登录 / 注册</el-button>
        </div>
      </el-header>

      <el-main class="wiki-main">
        <router-view />
      </el-main>
    </el-container>

    <AnnouncementDialog v-model="announcementVisible" :logs="announcementLogs" />
  </el-container>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { ArrowDown, Expand, Fold } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { logApi } from '@/api'
import AnnouncementDialog from '@/components/AnnouncementDialog.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// 侧边栏收起状态：记住用户选择；窄屏默认收起，保证内容区自适应
const STORAGE_KEY = 'wiki_sidebar_collapsed'
const collapsed = ref(
  localStorage.getItem(STORAGE_KEY) === '1' || window.innerWidth < 900
)

const announcementVisible = ref(false)
const announcementLogs = ref([])

onMounted(async () => {
  // 只在刚登录成功时弹一次；关闭后 pending 已清零，不会重复弹
  if (!userStore.announcementPending) {
    return
  }
  userStore.announcementPending = false
  try {
    const { data } = await logApi.recent(5)
    if (Array.isArray(data) && data.length) {
      announcementLogs.value = data
      announcementVisible.value = true
    }
  } catch {
    // 公告失败不打断主流程
  }
})

function toggleCollapse() {
  collapsed.value = !collapsed.value
  localStorage.setItem(STORAGE_KEY, collapsed.value ? '1' : '0')
}

// 路由表里带 icon 的子路由直接生成菜单，管理端菜单仅管理员可见，
// 详情页（hideInMenu）只做跳转、不进菜单
const menus = computed(() =>
  router
    .getRoutes()
    .find((r) => r.path === '/')
    .children.filter((child) => !child.meta.hideInMenu)
    .filter((child) => !child.meta.requiresAdmin || userStore.isAdmin)
    .map((child) => ({
      path: '/' + child.path,
      title: child.meta.title,
      icon: child.meta.icon
    }))
)

async function onCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
    return
  }
  if (command === 'logout') {
    await ElMessageBox.confirm('确定退出登录吗？', '提示', { type: 'warning' })
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
</script>

<style scoped>
.wiki-logo.collapsed {
  justify-content: center;
  padding: 0;
}

:deep(.role-tag) {
  --el-tag-text-color: #d6f546;
  --el-tag-border-color: rgba(214, 245, 70, 0.55);
  --el-tag-bg-color: rgba(214, 245, 70, 0.08);
}

.logo-mark {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0;
}

.wiki-header-left {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.collapse-btn {
  color: var(--wiki-text-secondary);
  flex: none;
}

.wiki-header-left .wiki-header-title {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.aside-footer {
  padding: 14px 18px;
  font-size: 11px;
  color: #6f7780;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  white-space: nowrap;
}

@media (max-width: 640px) {
  .wiki-header-user span:not(.el-tag) {
    display: none;
  }
}
</style>
