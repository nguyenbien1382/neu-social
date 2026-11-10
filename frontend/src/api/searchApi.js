import api from './axios';
import { unwrap } from './unwrap';

const get = (path, params) => api.get(`/search${path}`, { params }).then(unwrap);

export const searchApi = {
  suggest: (q) => get('/suggest', { q }),
  all: (q) => get('/all', { q }),
  users: (params, page = 0) => get('/users', { ...params, page, size: 20 }),
  posts: (params, page = 0) => get('/posts', { ...params, page, size: 10 }),
  documents: (params, page = 0) => get('/documents', { ...params, page, size: 20 }),
  groups: (params, page = 0) => get('/groups', { ...params, page, size: 12 }),

  history: () => get('/history'),
  saveKeyword: (keyword) => api.post('/search/history', { keyword }).then(unwrap),
  deleteHistory: (id) => api.delete(`/search/history/${id}`).then(unwrap),
  clearHistory: () => api.delete('/search/history').then(unwrap),
};
