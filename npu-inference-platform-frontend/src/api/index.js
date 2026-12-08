import axios from 'axios'
import { ElMessage } from 'element-plus'

const api = axios.create({
  baseURL: '/api',
  timeout: 15000
})

let isRefreshing = false
let refreshWaiters = []

export function clearAuth() {
  for (const key of ['token', 'refreshToken', 'userId', 'userName', 'userRole']) {
    localStorage.removeItem(key)
  }
}

function expireSession() {
  clearAuth()
  if (window.location.pathname !== '/login') window.location.href = '/login'
}

function canRefresh(config) {
  return config && !config._retried &&
    !config.url?.includes('/auth/login') && !config.url?.includes('/auth/refresh')
}

function retryRequest(config, token) {
  return api.request({
    ...config,
    _retried: true,
    headers: { ...config.headers, Authorization: `Bearer ${token}` }
  })
}

async function refreshSession(refreshToken) {
  try {
    const response = await axios.post('/api/auth/refresh', { refreshToken }, { timeout: api.defaults.timeout })
    const payload = response.data
    const data = payload?.data
    if (payload?.code !== 200 || !data?.token || !data.refreshToken) {
      throw new Error(payload?.message || '登录已过期')
    }
    if (localStorage.getItem('refreshToken') !== refreshToken) {
      throw new Error('登录状态已变更')
    }

    localStorage.setItem('token', data.token)
    localStorage.setItem('refreshToken', data.refreshToken)
    localStorage.setItem('userRole', data.role || 'USER')
    for (const { resolve } of refreshWaiters) resolve(data.token)
  } catch (error) {
    for (const { reject } of refreshWaiters) reject(error)
    if (localStorage.getItem('refreshToken') === refreshToken) expireSession()
  } finally {
    refreshWaiters = []
    isRefreshing = false
  }
}

function refreshAndRetry(config, error) {
  const refreshToken = localStorage.getItem('refreshToken')
  if (!refreshToken) {
    expireSession()
    return Promise.reject(error)
  }

  // A delayed 401 may belong to a request sent before the latest rotation.
  const token = localStorage.getItem('token')
  const authorization = config.headers?.Authorization
  if (!isRefreshing && token && authorization && authorization !== `Bearer ${token}`) {
    return retryRequest(config, token)
  }

  const refreshedToken = new Promise((resolve, reject) => {
    refreshWaiters.push({ resolve, reject })
  })
  if (!isRefreshing) {
    isRefreshing = true
    refreshSession(refreshToken)
  }
  return refreshedToken.then((newToken) => retryRequest(config, newToken))
}

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => {
    const payload = response.data
    // Spring's exception handler can wrap routing errors in an HTTP 200 response.
    const fallback = response.config.routeFallback
    if (fallback && payload?.code === 500 &&
        /(?:No static resource\b|Request method '[A-Z]+' is not supported)/.test(payload.message)) {
      return api.request({ ...response.config, ...fallback, routeFallback: undefined })
    }
    if (!payload || payload.code !== 200) {
      const message = payload?.message || '接口请求失败'
      const error = new Error(message)
      error.code = payload?.code
      if (payload?.code === 401 && canRefresh(response.config)) {
        return refreshAndRetry(response.config, error)
      }
      if (!response.config.suppressErrorToast && !(response.config.suppressForbiddenToast && payload?.code === 403)) {
        ElMessage.error(message)
      }
      return Promise.reject(error)
    }
    return response
  },
  (error) => {
    const status = error.response?.status
    if (status === 401 && canRefresh(error.config)) {
      return refreshAndRetry(error.config, error)
    }
    const fallback = error.config?.routeFallback
    if (fallback && (status === 404 || status === 405)) {
      return api.request({ ...error.config, ...fallback, routeFallback: undefined })
    }
    const message = error.response?.data?.message || error.message || '网络错误'
    const forbidden = status === 403 || error.response?.data?.code === 403
    if (!error.config?.suppressErrorToast && !(error.config?.suppressForbiddenToast && forbidden)) {
      ElMessage.error(status ? `${status}: ${message}` : message)
    }
    return Promise.reject(error)
  }
)

export default api
