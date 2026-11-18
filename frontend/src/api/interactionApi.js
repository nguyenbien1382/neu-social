import api from './axios';
import { unwrap } from './unwrap';

export const interactionApi = {
  like: (postId) => api.put(`/posts/${postId}/like`).then(unwrap),
  unlike: (postId) => api.delete(`/posts/${postId}/like`).then(unwrap),
  save: (postId) => api.put(`/posts/${postId}/save`).then(unwrap),
  unsave: (postId) => api.delete(`/posts/${postId}/save`).then(unwrap),
  likers: (postId, page = 0) => api.get(`/posts/${postId}/likes`, { params: { page, size: 20 } }).then(unwrap),

  comments: (postId, before) =>
    api.get(`/posts/${postId}/comments`, { params: { before, size: 10 } }).then(unwrap),
  replies: (commentId, after) =>
    api.get(`/comments/${commentId}/replies`, { params: { after, size: 50 } }).then(unwrap),
  createComment: (postId, body) => api.post(`/posts/${postId}/comments`, body).then(unwrap),
  updateComment: (id, content) => api.put(`/comments/${id}`, { content }).then(unwrap),
  deleteComment: (id) => api.delete(`/comments/${id}`).then(unwrap),
  likeComment: (id) => api.put(`/comments/${id}/like`).then(unwrap),       // { liked, likeCount }
  unlikeComment: (id) => api.delete(`/comments/${id}/like`).then(unwrap),

  share: (postId, body) => api.post(`/posts/${postId}/share`, body).then(unwrap),
};
