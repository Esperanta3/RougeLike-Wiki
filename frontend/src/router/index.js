import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/',
    component: () => import('@/layout/MainLayout.vue'),
    redirect: '/themes',
    children: [
      {
        path: 'themes',
        name: 'themes',
        component: () => import('@/views/ThemeListView.vue'),
        meta: { title: '主题', icon: 'Collection' }
      },
      {
        path: 'themes/:id',
        name: 'themeDetail',
        component: () => import('@/views/ThemeDetailView.vue'),
        meta: { title: '主题详情', hideInMenu: true }
      },
      {
        path: 'my-requests',
        name: 'myRequests',
        component: () => import('@/views/MyRequestsView.vue'),
        meta: { title: '我的申请', icon: 'EditPen', requiresAuth: true }
      },
      {
        path: 'review',
        name: 'review',
        component: () => import('@/views/ReviewView.vue'),
        meta: { title: '申请审核', icon: 'Checked', requiresAuth: true, requiresAdmin: true }
      },
      {
        path: 'logs',
        name: 'logs',
        component: () => import('@/views/OperationLogView.vue'),
        meta: { title: '操作日志', icon: 'Document', requiresAuth: true, requiresAdmin: true }
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/ProfileView.vue'),
        meta: { title: '个人中心', icon: 'User', requiresAuth: true }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/themes'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to) => {
  const userStore = useUserStore()
  document.title = to.meta.title ? `${to.meta.title} · 集成战略 Wiki` : '集成战略 Wiki'

  if (to.meta.requiresAuth && !userStore.isLogin) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !userStore.isAdmin) {
    return { name: 'themes' }
  }
  return true
})

export default router
