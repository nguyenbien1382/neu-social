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
  blockMessages: (id) => api.post(`/users/${id}/chat-block`).then(unwrap),
  unblockMessages: (id) => api.delete(`/users/${id}/chat-block`).then(unwrap),

  friends: list('/friends'),
  // Every friend, for pickers: the backend caps a page at 50, so walk through all the pages
  allFriends: async () => {
    const items = [];
    for (let page = 0; ; page += 1) {
      const res = await api.get('/friends', { params: { page, size: 50 } }).then(unwrap);
      items.push(...res.items);
      if (!res.hasNext) return items;
    }
  },
  incoming: list('/friends/requests/incoming'),
  outgoing: list('/friends/requests/outgoing'),
  blocks: list('/users/me/blocks'),
  chatBlocks: list('/users/me/chat-blocks'),

  // Someone else's lists (403 when their profile is restricted). kind = friends | followers | following | mutual-friends
  userList: (userId, kind, page = 0) =>
    api.get(`/users/${userId}/${kind}`, { params: { page, size: 20 } }).then(unwrap),
  // [{ user, mutualFriends, reason }]
  suggestions: (size = 5) => api.get('/users/suggestions', { params: { size } }).then(unwrap),
};
