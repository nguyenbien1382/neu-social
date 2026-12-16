import api from './axios';
import { unwrap } from './unwrap';

export const chatApi = {
  // requests = true lists the message requests ("Tin nhắn chờ") instead of the normal inbox
  list: (page = 0, requests = false) =>
    api.get('/conversations', { params: { page, size: 20, requests } }).then(unwrap),
  unreadCount: () => api.get('/conversations/unread-count').then(unwrap),
  requestCount: () => api.get('/conversations/requests/count').then(unwrap),
  acceptRequest: (id) => api.post(`/conversations/${id}/accept`).then(unwrap),
  declineRequest: (id) => api.delete(`/conversations/${id}/request`).then(unwrap),
  reads: (id) => api.get(`/conversations/${id}/reads`).then(unwrap),          // [{ user, lastReadAt }]
  typing: (id) => api.post(`/conversations/${id}/typing`).then(unwrap),
  search: (id, q, before) =>
    api.get(`/conversations/${id}/messages/search`, { params: { q, before, size: 20 } }).then(unwrap),
  get: (id) => api.get(`/conversations/${id}`).then(unwrap),
  openDirect: (accountId) => api.post('/conversations/direct', { accountId }).then(unwrap),
  createGroup: (body) => api.post('/conversations/group', body).then(unwrap),
  rename: (id, name) => api.put(`/conversations/${id}`, { name }).then(unwrap),
  deleteGroup: (id) => api.delete(`/conversations/${id}`).then(unwrap),
  changeAvatar: (id, avatarFileId) => api.put(`/conversations/${id}/avatar`, { avatarFileId }).then(unwrap),
  members: (id) => api.get(`/conversations/${id}/members`).then(unwrap),
  addMembers: (id, memberIds) => api.post(`/conversations/${id}/members`, { memberIds }).then(unwrap),
  removeMember: (id, accountId) => api.delete(`/conversations/${id}/members/${accountId}`).then(unwrap),
  leave: (id) => api.post(`/conversations/${id}/leave`).then(unwrap),
  mute: (id, muted) => api.put(`/conversations/${id}/mute`, { muted }).then(unwrap),
  clearDirect: (id) => api.post(`/conversations/${id}/clear`).then(unwrap),
  blockMessages: (id) => api.post(`/conversations/${id}/block-messages`).then(unwrap),
  unblockMessages: (id) => api.delete(`/conversations/${id}/block-messages`).then(unwrap),
  markRead: (id) => api.post(`/conversations/${id}/read`).then(unwrap),
  messages: (id, before) =>
    api.get(`/conversations/${id}/messages`, { params: { before, size: 30 } }).then(unwrap),
  send: (id, body) => api.post(`/conversations/${id}/messages`, body).then(unwrap),
  pins: (id) => api.get(`/conversations/${id}/pins`).then(unwrap),

  // Actions on one message
  edit: (messageId, content) => api.put(`/messages/${messageId}`, { content }).then(unwrap),
  recall: (messageId) => api.post(`/messages/${messageId}/recall`).then(unwrap),
  hide: (messageId) => api.post(`/messages/${messageId}/hide`).then(unwrap),
  pin: (messageId) => api.put(`/messages/${messageId}/pin`).then(unwrap),
  unpin: (messageId) => api.delete(`/messages/${messageId}/pin`).then(unwrap),
  react: (messageId, emoji) => api.put(`/messages/${messageId}/reaction`, { emoji }).then(unwrap),
  unreact: (messageId) => api.delete(`/messages/${messageId}/reaction`).then(unwrap),
  forward: (messageId, conversationIds) =>
    api.post(`/messages/${messageId}/forward`, { conversationIds }).then(unwrap),
};
