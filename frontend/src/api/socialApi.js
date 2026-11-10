import api from './axios';
import { unwrap } from './unwrap';

const list = (url) => (page = 0) => api.get(url, { params: { page, size: 20 } }).then(unwrap);

export const socialApi = {
  relationship: (id) => api.get(`/users/${id}/relationship`).then(unwrap),

  sendRequest: (id) => api.post(`/friends/requests/${id}`).then(unwrap),
  cancelRequest: (id) => api.delete(`/friends/requests/${id}`).then(unwrap),
  accept: (id) => api.post(`/friends/requests/${id}/accept`).then(unwrap),
  reject: (id) => api.post(`/friends/requests/${id}/reject`).then(unwrap),
  unfriend: (id) => api.delete(`/friends/${id}`).then(unwrap),

  follow: (id) => api.post(`/users/${id}/follow`).then(unwrap),
  unfollow: (id) => api.delete(`/users/${id}/follow`).then(unwrap),
  block: (id) => api.post(`/users/${id}/block`).then(unwrap),
  unblock: (id) => api.delete(`/users/${id}/block`).then(unwrap),

  friends: list('/friends'),
  // One big page for pickers (the backend caps a page at 50)
  allFriends: () => api.get('/friends', { params: { page: 0, size: 50 } }).then(unwrap),
  incoming: list('/friends/requests/incoming'),
  outgoing: list('/friends/requests/outgoing'),
  blocks: list('/users/me/blocks'),
};
