import api from './index'

export function setKey(key, value) {
  return api.post('/redis/set', null, { params: { key, value } })
}

export function getKey(key) {
  return api.get('/redis/get', { params: { key } })
}

export function deleteKey(key) {
  return api.delete('/redis/delete', { params: { key } })
}

export function setKeyExpire(key, value, seconds) {
  return api.post('/redis/set-expire', null, { params: { key, value, seconds } })
}

export async function getRedisInfo() {
  try {
    await api.get('/redis/get', { params: { key: '__frontend_ping__' } })
    return { data: { connected: true, version: 'available' } }
  } catch (error) {
    return { data: { connected: false, version: '' } }
  }
}
