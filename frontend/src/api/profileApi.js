import api from './axios';
import { unwrap } from './unwrap';

export const profileApi = {
  getMine: () => api.get('/users/me/profile').then(unwrap),
  get: (id) => api.get(`/users/${id}`).then(unwrap),
  updateMine: (body) => api.put('/users/me/profile', body).then(unwrap),
  // Pictures from someone's posts, newest first: page of { image, postId, postedAt }
  photos: (id, page = 0) => api.get(`/users/${id}/photos`, { params: { page, size: 24 } }).then(unwrap),
};

export const catalogApi = {
  faculties: () => api.get('/catalog/faculties').then(unwrap),
  majors: () => api.get('/catalog/majors').then(unwrap),
  tags: () => api.get('/catalog/tags').then(unwrap),
  courses: (facultyId) => api.get('/catalog/courses', { params: { facultyId } }).then(unwrap),
};