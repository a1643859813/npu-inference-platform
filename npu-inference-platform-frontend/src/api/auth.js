import api from './index'

export function login(data) {
  return api.post('/auth/login', data)
}

export function refreshTokenApi(refreshToken) {
  return api.post('/auth/refresh', { refreshToken })
}

export function register(data) {
  return api.post('/auth/register', data)
}

export function getCurrentUser() {
  return api.get('/auth/me')
}

export function logout() {
  return api.post('/auth/logout')
}
