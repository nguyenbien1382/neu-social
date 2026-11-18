import api from './axios';
import { unwrap } from './unwrap';

export const courseApi = {
  // params: { q, facultyId, followed }
  list: (params, page = 0) => api.get('/courses', { params: { ...params, page, size: 12 } }).then(unwrap),
  followed: () => api.get('/courses/followed').then(unwrap),
  get: (id) => api.get(`/courses/${id}`).then(unwrap),
  follow: (id) => api.put(`/courses/${id}/follow`).then(unwrap),
  unfollow: (id) => api.delete(`/courses/${id}/follow`).then(unwrap),
  posts: (id, before) => api.get(`/courses/${id}/posts`, { params: { before, size: 10 } }).then(unwrap),
  documents: (id, params, page = 0) =>
    api.get(`/courses/${id}/documents`, { params: { ...params, page, size: 20 } }).then(unwrap),
};
