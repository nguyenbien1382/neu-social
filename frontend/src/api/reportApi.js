import api from './axios';
import { unwrap } from './unwrap';

export const reportApi = {
  create: (body) => api.post('/reports', body).then(unwrap),
  // what the current user reported, readable even after it was hidden or locked
  content: (id) => api.get(`/reports/${id}/content`).then(unwrap),
};
