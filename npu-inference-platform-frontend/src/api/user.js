import api from './index'

export function getUsers() {
  return api.get('/users')
}

export function getUser(id) {
  return api.get(`/users/${id}`)
}

export function createUser(data) {
  return api.post('/users', data)
}

export function updateUser(id, data) {
  return api.put(`/users/${id}`, data)
}

export function updateUserRole(id, role) {
  return api.put(`/users/${id}/role`, { role })
}

export function deleteUser(id) {
  return api.delete(`/users/${id}`)
}

export function searchUsers(params) {
  return api.get('/users/search', { params })
}

export function getUsersPage(params) {
  return api.get('/users/page', { params })
}

export function listUsers(params = {}) {
  return api.get('/users/page', {
    params: {
      pageNum: params.pageNum ?? params.page ?? 1,
      pageSize: params.pageSize ?? params.size ?? 10
    }
  })
}
