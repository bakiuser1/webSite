import axios from 'axios'
import router from '../router'
import { useUserStore } from '../stores/user'

/** 后端统一响应结构 */
export interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1').replace(/\/$/, '')

const http = axios.create({
  // 直连网关（8080），走 CORS；绕开 vite 代理（Node22 与 Netty 的 chunked 响应存在 "Data after Connection: close" 兼容问题）
  baseURL: API_BASE_URL,
  timeout: 10000,
})

/** 登录失效的统一处理：清掉本地登录态并回登录页（axios 与原生 fetch 两条路都走这里） */
export function handleUnauthorized() {
  try {
    useUserStore().logout()
  } catch {
    localStorage.removeItem('token')
    localStorage.removeItem('username')
    localStorage.removeItem('avatarUrl')
  }
  const currentPath = router.currentRoute.value.fullPath
  const redirect = currentPath && currentPath !== '/login' ? currentPath : undefined
  router.push({ name: 'login', query: redirect ? { redirect } : undefined })
}

// 请求拦截：自动带 token
http.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截：统一处理 Result 结构，code != 0 视为失败
http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) {
        return body
      }
      // 未登录 / 过期（下游服务以 HTTP 200 + code 40100 返回的情况）
      if (body.code === 40100) {
        handleUnauthorized()
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (err) => {
    // 网关直接以 HTTP 401 拒绝（凭证缺失或过期）
    if (err.response?.status === 401 || err.response?.data?.code === 40100) {
      handleUnauthorized()
      return Promise.reject(new Error('登录已过期，请重新登录'))
    }
    const msg = err.response?.data?.message || err.message || '网络错误'
    return Promise.reject(new Error(msg))
  },
)

export default http
