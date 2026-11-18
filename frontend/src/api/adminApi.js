import api from './axios';
import { unwrap } from './unwrap';

const get = (path, params) => api.get(`/admin${path}`, { params }).then(unwrap);
const post = (path, body = {}) => api.post(`/admin${path}`, body).then(unwrap);

export const adminApi = {
  dashboard: () => get('/dashboard'),
  reports: (params, page = 0) => get('/reports', { ...params, page, size: 15 }),
  handleReport: (id, body) => post(`/reports/${id}/handle`, body),
  accounts: (params, page = 0) => get('/accounts', { ...params, page, size: 15 }),
  posts: (params, page = 0) => get('/posts', { ...params, page, size: 15 }),
  groups: (params, page = 0) => get('/groups', { ...params, page, size: 15 }),
  courses: (params, page = 0) => get('/courses', { ...params, page, size: 15 }),
  logs: (params, page = 0) => get('/logs', { page, size: 20 }),
  // stats('users', { from, to, majorId }) -> GET /admin/statistics/users
  stats: (name, params) => get(`/statistics/${name}`, params),
  // moderate('accounts', 5, 'lock', 'lý do') -> POST /admin/accounts/5/lock
  moderate: (target, id, action, note) => post(`/${target}/${id}/${action}`, { note }),
};
