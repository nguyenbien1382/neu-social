import axios from 'axios';
import { tokenStorage } from '../utils/tokenStorage';

const api = axios.create({ baseURL: '/api' });

// Attach the access token to every request
api.interceptors.request.use((config) => {
  const token = tokenStorage.getAccess();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// When the access token has expired (401), refresh once and retry the request
let refreshPromise = null;
const NO_RETRY = ['/auth/login', '/auth/refresh'];

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;
    const canRetry =
      error.response?.status === 401 &&
      original &&
      !original._retry &&
      !NO_RETRY.includes(original.url) &&
      tokenStorage.getRefresh();

    if (!canRetry) return Promise.reject(error);

    original._retry = true;
    try {
      // If several requests fail at once, they all wait for the same refresh call
      refreshPromise ??= axios
        .post('/api/auth/refresh', { refreshToken: tokenStorage.getRefresh() })
        .then((res) => {
          const { accessToken, refreshToken } = res.data.data;
          tokenStorage.save(accessToken, refreshToken);
          return accessToken;
        })
        .finally(() => {
          refreshPromise = null;
        });

      const newToken = await refreshPromise;
      original.headers.Authorization = `Bearer ${newToken}`;
      return api(original);
    } catch (refreshError) {
      tokenStorage.clear();
      window.location.href = '/login';
      return Promise.reject(refreshError);
    }
  }
);

export default api;
