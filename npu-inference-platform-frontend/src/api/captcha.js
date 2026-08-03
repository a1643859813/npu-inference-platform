import api from './index'

export function sendCaptcha(email) {
  return api.post('/captcha/send', null, { params: { email } })
}

export function verifyCaptcha(email, code) {
  return api.post('/captcha/verify', null, { params: { email, code } })
}