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
  // The public course list already carries postCount / groupCount / faculty
  courses: (params, page = 0) => api.get('/courses', { params: { ...params, page, size: 15 } }).then(unwrap),
  logs: (params, page = 0) => get('/logs', { page, size: 20 }),
  // stats('users', { from, to, majorId }) -> GET /admin/statistics/users
  stats: (name, params) => get(`/statistics/${name}`, params),
  /** Download a formal PDF report: type = 'users' | 'courses' | 'violations' | 'all'. */
  exportStats: async (type = 'all', params = {}) => {
    const res = await api.get('/admin/statistics/export', {
      params: { type, ...params },
      responseType: 'blob',
    });
    const header = res.headers['content-disposition'] ?? '';
    const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(header);
    const asciiMatch = /filename="?([^";]+)"?/i.exec(header);
    const filename = utf8Match
      ? decodeURIComponent(utf8Match[1])
      : (asciiMatch?.[1] ?? `bao-cao-thong-ke-${type}.pdf`);
    const url = URL.createObjectURL(res.data);
    try {
      const a = document.createElement('a');
      a.href = url;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      a.remove();
    } finally {
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    }
  },
  // moderate('accounts', 5, 'lock', 'lý do') -> POST /admin/accounts/5/lock
  // extra goes into the body too, e.g. { days: 7 } for 'suspend'
  moderate: (target, id, action, note, extra = {}) => post(`/${target}/${id}/${action}`, { note, ...extra }),

  // kind = faculties | majors | courses | tags. Reads stay on GET /catalog/...
  createCatalog: (kind, body) => post(`/catalog/${kind}`, body),
  updateCatalog: (kind, id, body) => api.put(`/admin/catalog/${kind}/${id}`, body).then(unwrap),
  deleteCatalog: (kind, id) => api.delete(`/admin/catalog/${kind}/${id}`).then(unwrap),
};
