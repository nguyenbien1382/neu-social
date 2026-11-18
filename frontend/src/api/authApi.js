import api from './axios';
import { unwrap } from './unwrap';

export const authApi = {
  register: (body) => api.post('/auth/register', body).then(unwrap),
  verify: (body) => api.post('/auth/verify', body).then(unwrap),
  resendCode: (email) => api.post('/auth/resend-code', { email }).then(unwrap),
  login: (body) => api.post('/auth/login', body).then(unwrap),
  forgotPassword: (email) => api.post('/auth/forgot-password', { email }).then(unwrap),
  resetPassword: (body) => api.post('/auth/reset-password', body).then(unwrap),
  me: () => api.get('/auth/me').then(unwrap),

  changePassword: (body) => api.put('/users/me/password', body).then(unwrap),   // { currentPassword, newPassword }
  deleteAccount: (password) => api.post('/users/me/delete', { password }).then(unwrap),
};