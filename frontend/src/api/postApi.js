import api from './axios';
import { unwrap } from './unwrap';

export const postApi = {
  feed: (before) => api.get('/posts/feed', { params: { before, size: 10 } }).then(unwrap),
  userPosts: (userId, before) =>
    api.get(`/users/${userId}/posts`, { params: { before, size: 10 } }).then(unwrap),
  get: (id) => api.get(`/posts/${id}`).then(unwrap),
  create: (body) => api.post('/posts', body).then(unwrap),
  update: (id, body) => api.put(`/posts/${id}`, body).then(unwrap),
  remove: (id) => api.delete(`/posts/${id}`).then(unwrap),
};
