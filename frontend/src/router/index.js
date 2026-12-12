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
    redirect: '/relics',
    children: [
      {
        path: 'relics',
        name: 'relics',
        component: () => import('@/views/RelicPoolView.vue'),
        meta: { title: '藏品池', icon: 'Coin' }
      },
      {
        path: 'events',
        name: 'events',
        component: () => import('@/views/EventListView.vue'),
        meta: { title: '事件节点', icon: 'Compass' }
      },
      {
        path: 'coins',
        name: 'coins',
        component: () => import('@/views/TokenPoolView.vue'),
        props: { kind: 'COIN' },
        meta: { title: '通宝', icon: 'Medal' }
      },
      {
        path: 'parts',
        name: 'parts',
        component: () => import('@/views/TokenPoolView.vue'),
        props: { kind: 'PART' },
        meta: { title: '零件', icon: 'Box' }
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
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/ProfileView.vue'),
        meta: { title: '个人中心', icon: 'User', requiresAuth: true }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/relics'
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
    return { name: 'relics' }
  }
  return true
})

export default router
