import { createContext, useContext, useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { authApi } from '../api/authApi';
import { tokenStorage } from '../utils/tokenStorage';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  // Only wait for /auth/me when there is a token to check; logged-out visitors see the page at once
  const [loading, setLoading] = useState(() => Boolean(tokenStorage.getAccess()));
  const queryClient = useQueryClient();

  // On page load: if a token exists, ask the backend who we are
  useEffect(() => {
    if (!tokenStorage.getAccess()) return;
    authApi
      .me()
      .then(setUser)
      .catch(() => tokenStorage.clear())
      .finally(() => setLoading(false));
  }, []);

  const login = async (email, password) => {
    const data = await authApi.login({ email, password });
    tokenStorage.save(data.accessToken, data.refreshToken);
    setUser(data.user);
    return data.user;
  };

  const logout = () => {
    tokenStorage.clear();
    setUser(null);
    // Drop everything cached for this user (feed, chats, notifications...), so whoever logs in next
    // in this tab never sees it, not even for the moment before their own data loads
    queryClient.clear();
  };

  const updateUser = (changes) => setUser((u) => (u ? { ...u, ...changes } : u));

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, updateUser }}>
      {children}
    </AuthContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export const useAuth = () => useContext(AuthContext);