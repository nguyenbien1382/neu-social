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
const PUBLIC_PATHS = ['/login', '/register', '/verify', '/forgot-password', '/reset-password'];

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;
    const canRetry =
      error.response?.status === 401 &&
      original &&
      !original._retry &&
      !NO_RETRY.some((p) => original.url?.startsWith(p)) &&
      tokenStorage.getRefresh();

    if (!canRetry) return Promise.reject(error);

    original._retry = true;
    let newToken;
    try {
      // If several requests fail at once, they all wait for the same refresh call
      refreshPromise ??= axios
        .post('/api/auth/refresh', { refreshToken: tokenStorage.getRefresh() })
        .then((res) => {
          const payload = res.data?.data;
          if (!payload?.accessToken || !payload?.refreshToken) throw new Error('Invalid refresh response');
          tokenStorage.save(payload.accessToken, payload.refreshToken);
          return payload.accessToken;
        })
        .finally(() => {
          refreshPromise = null;
        });

      newToken = await refreshPromise;
    } catch (refreshError) {
      const status = refreshError?.response?.status;
      const isAuthFailure =
        refreshError?.message === 'Invalid refresh response' ||
        status === 400 || status === 401 || status === 403;
      if (isAuthFailure) {
        tokenStorage.clear();
        if (!PUBLIC_PATHS.includes(window.location.pathname)) {
          window.location.href = '/login';
        }
      }
      return Promise.reject(refreshError);
    }
    original.headers.Authorization = `Bearer ${newToken}`;
    return api(original);
  }
);

export default api;
