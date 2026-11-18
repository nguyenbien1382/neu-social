import api from './axios';
import { unwrap } from './unwrap';

// Feeds the home page can show, by tab
const FEED_PATH = {
  all: '/posts/feed',                    // everything you may see (existing feed)
  following: '/posts/feed/following',    // friends, people you follow, groups you joined
  saved: '/posts/feed/saved',            // newest save first
  liked: '/posts/feed/liked',            // newest like first
};

// A hashtag may arrive with or without "#", in any case; the backend accepts both
const tagPath = (tag) => encodeURIComponent(tag.replace(/^#/, ''));

export const postApi = {
  feed: (kind, before) => api.get(FEED_PATH[kind], { params: { before, size: 10 } }).then(unwrap),
  userPosts: (userId, before) =>
    api.get(`/users/${userId}/posts`, { params: { before, size: 10 } }).then(unwrap),
  get: (id) => api.get(`/posts/${id}`).then(unwrap),
  create: (body) => api.post('/posts', body).then(unwrap),
  update: (id, body) => api.put(`/posts/${id}`, body).then(unwrap),
  remove: (id) => api.delete(`/posts/${id}`).then(unwrap),

  // Q&A: status = ALL | UNANSWERED | UNSOLVED | SOLVED
  questions: (params, before) =>
    api.get('/posts/questions', { params: { ...params, before, size: 10 } }).then(unwrap),
  acceptAnswer: (id, commentId) => api.put(`/posts/${id}/accepted-answer`, { commentId }).then(unwrap),
  unacceptAnswer: (id) => api.delete(`/posts/${id}/accepted-answer`).then(unwrap),

  // optionIds = [] takes the vote back
  vote: (id, optionIds) => api.put(`/posts/${id}/poll/votes`, { optionIds }).then(unwrap),

  pin: (id) => api.put(`/posts/${id}/pin`).then(unwrap),
  unpin: (id) => api.delete(`/posts/${id}/pin`).then(unwrap),

  hashtagPosts: (tag, before) =>
    api.get(`/hashtags/${tagPath(tag)}/posts`, { params: { before, size: 10 } }).then(unwrap),
  trendingHashtags: () => api.get('/hashtags/trending').then(unwrap),
};
