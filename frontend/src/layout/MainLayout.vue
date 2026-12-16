<template>
  <el-container class="wiki-layout">
    <el-aside width="208px" class="wiki-aside">
      <div class="wiki-logo">
        <span>集成战略</span>
        <small>WIKI</small>
      </div>

      <el-menu
        :default-active="route.path"
        router
        class="wiki-menu"
        background-color="transparent"
        text-color="#c9cdd6"
        active-text-color="#ffffff"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.title }}</span>
        </el-menu-item>
      </el-menu>

      <div class="aside-footer">
        <span>数据由玩家共同维护</span>
      </div>
    </el-aside>

    <el-container>
      <el-header class="wiki-header">
        <div class="wiki-header-title">{{ route.meta.title || '集成战略 Wiki' }}</div>

        <div class="wiki-header-user">
          <template v-if="userStore.isLogin">
            <el-tag size="small" :type="userStore.isAdmin ? 'danger' : 'info'" effect="plain">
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
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { ArrowDown } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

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
.aside-footer {
  padding: 14px 18px;
  font-size: 11px;
  color: #6f7780;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}
</style>
