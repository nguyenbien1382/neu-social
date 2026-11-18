import api from './axios';
import { unwrap } from './unwrap';

// Feeds the home page can show, by tab
const FEED_PATH = {
  all: '/posts/feed',                    // everything you may see (existing feed)
  following: '/posts/feed/following',    // friends, people you follow, groups you joined
  saved: '/posts/feed/saved',            // newest save first
  liked: '/posts/feed/liked',            // newest like first
};

export const postApi = {
  feed: (kind, before) => api.get(FEED_PATH[kind], { params: { before, size: 10 } }).then(unwrap),
  userPosts: (userId, before) =>
    api.get(`/users/${userId}/posts`, { params: { before, size: 10 } }).then(unwrap),
  get: (id) => api.get(`/posts/${id}`).then(unwrap),
  create: (body) => api.post('/posts', body).then(unwrap),
  update: (id, body) => api.put(`/posts/${id}`, body).then(unwrap),
  remove: (id) => api.delete(`/posts/${id}`).then(unwrap),
};
