import api from './axios';
import { unwrap } from './unwrap';

export const notificationApi = {
  list: (before) => api.get('/notifications', { params: { before, size: 15 } }).then(unwrap),
  unreadCount: () => api.get('/notifications/unread-count').then(unwrap),
  markRead: (id) => api.post(`/notifications/${id}/read`).then(unwrap),
  markAllRead: () => api.post('/notifications/read-all').then(unwrap),
};
