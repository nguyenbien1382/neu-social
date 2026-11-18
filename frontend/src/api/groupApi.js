import api from './axios';
import { unwrap } from './unwrap';

export const groupApi = {
  discover: (filters, page = 0) => api.get('/groups', { params: { ...filters, page, size: 12 } }).then(unwrap),
  mine: (status, page = 0, size = 12) => api.get('/groups/mine', { params: { status, page, size } }).then(unwrap),
  suggested: (size = 6) => api.get('/groups/suggested', { params: { size } }).then(unwrap),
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
  // ban = also keep them out; reason is optional
  removeMember: (id, accountId, { ban = false, reason } = {}) =>
    api.delete(`/groups/${id}/members/${accountId}`, { params: { ban: ban || undefined, reason: reason || undefined } })
      .then(unwrap),
  transferOwner: (id, accountId) => api.put(`/groups/${id}/owner`, { accountId }).then(unwrap),
  setRole: (id, accountId, role) => api.put(`/groups/${id}/members/${accountId}/role`, { role }).then(unwrap),

  bans: (id, page = 0) => api.get(`/groups/${id}/bans`, { params: { page, size: 20 } }).then(unwrap),
  ban: (id, accountId, reason) =>
    api.post(`/groups/${id}/bans/${accountId}`, null, { params: { reason: reason || undefined } }).then(unwrap),
  unban: (id, accountId) => api.delete(`/groups/${id}/bans/${accountId}`).then(unwrap),

  inviteCandidates: (id) => api.get(`/groups/${id}/invite-candidates`).then(unwrap),
  invite: (id, accountIds) => api.post(`/groups/${id}/invites`, { accountIds }).then(unwrap),
  acceptInvite: (id) => api.post(`/groups/${id}/invites/accept`).then(unwrap),
  declineInvite: (id) => api.delete(`/groups/${id}/invites`).then(unwrap),
  myInvites: (page = 0) => api.get('/groups/invites', { params: { page, size: 12 } }).then(unwrap),

  posts: (id, before) => api.get(`/groups/${id}/posts`, { params: { before, size: 10 } }).then(unwrap),
  pinned: (id) => api.get(`/groups/${id}/pinned`).then(unwrap),
  createPost: (id, body) => api.post(`/groups/${id}/posts`, body).then(unwrap),
  documents: (id, page = 0) => api.get(`/groups/${id}/documents`, { params: { page, size: 20 } }).then(unwrap),

  deadlines: (id, past = false) => api.get(`/groups/${id}/deadlines`, { params: { past } }).then(unwrap),
  createDeadline: (id, body) => api.post(`/groups/${id}/deadlines`, body).then(unwrap),
  deleteDeadline: (id, deadlineId) => api.delete(`/groups/${id}/deadlines/${deadlineId}`).then(unwrap),
  upcomingDeadlines: () => api.get('/groups/deadlines/upcoming').then(unwrap),
};
