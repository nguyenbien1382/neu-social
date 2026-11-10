import api from './axios';
import { unwrap } from './unwrap';

export const groupApi = {
  discover: (filters, page = 0) => api.get('/groups', { params: { ...filters, page, size: 12 } }).then(unwrap),
  mine: (status, page = 0, size = 12) => api.get('/groups/mine', { params: { status, page, size } }).then(unwrap),
  get: (id) => api.get(`/groups/${id}`).then(unwrap),
  create: (body) => api.post('/groups', body).then(unwrap),
  update: (id, body) => api.put(`/groups/${id}`, body).then(unwrap),
  remove: (id) => api.delete(`/groups/${id}`).then(unwrap),

  join: (id) => api.post(`/groups/${id}/join`).then(unwrap),
  leave: (id) => api.delete(`/groups/${id}/membership`).then(unwrap),
  members: (id, page = 0) => api.get(`/groups/${id}/members`, { params: { page, size: 20 } }).then(unwrap),
  requests: (id, page = 0) => api.get(`/groups/${id}/requests`, { params: { page, size: 20 } }).then(unwrap),
  approve: (id, accountId) => api.post(`/groups/${id}/requests/${accountId}/approve`).then(unwrap),
  reject: (id, accountId) => api.delete(`/groups/${id}/requests/${accountId}`).then(unwrap),
  removeMember: (id, accountId) => api.delete(`/groups/${id}/members/${accountId}`).then(unwrap),
  transferOwner: (id, accountId) => api.put(`/groups/${id}/owner`, { accountId }).then(unwrap),

  posts: (id, before) => api.get(`/groups/${id}/posts`, { params: { before, size: 10 } }).then(unwrap),
  createPost: (id, body) => api.post(`/groups/${id}/posts`, body).then(unwrap),
  documents: (id, page = 0) => api.get(`/groups/${id}/documents`, { params: { page, size: 20 } }).then(unwrap),
};
