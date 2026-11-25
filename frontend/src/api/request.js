import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

/**
 * Axios 实例。
 *
 * 后端统一返回 { code, message, data }，业务成功与否只看 code，
 * 因此这里把 HTTP 200 但 code != 200 的情况也当失败处理。
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截：自动携带 JWT
request.interceptors.request.use((config) => {
  const userStore = useUserStore()
  if (userStore.token) {
    config.headers.Authorization = `Bearer ${userStore.token}`
  }
  return config
})

// 响应拦截：拆掉 Result 外壳，业务代码直接拿 data
request.interceptors.response.use(
  async (response) => {
    const res = response.data
    if (res.code === 200) {
      return res
    }

    if (res.code === 401) {
      const userStore = useUserStore()
      userStore.logout()
      // 动态引入，避免 request → router → view → api → request 的循环依赖
      const { default: router } = await import('@/router')
      router.replace({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    }

    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  (error) => {
    const message = error.response
      ? `请求失败（${error.response.status}）`
      : '无法连接服务器，请确认后端已启动'
    ElMessage.error(message)
    return Promise.reject(error)
  }
)

export default request
