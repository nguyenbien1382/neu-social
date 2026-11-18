import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import FullPageLoader from './ui/FullPageLoader';

// Only for logged-in users
export function ProtectedRoute() {
  const { user, loading } = useAuth();
  if (loading) return <FullPageLoader />;
  return user ? <Outlet /> : <Navigate to="/login" replace />;
}

// Only for logged-out users (login, register...)
export function GuestRoute() {
  const { user, loading } = useAuth();
  if (loading) return <FullPageLoader />;
  return user ? <Navigate to="/" replace /> : <Outlet />;
}

// Only for admins (used from Phase 9)
export function AdminRoute() {
  const { user, loading } = useAuth();
  if (loading) return <FullPageLoader />;
  return user?.role === 'ADMIN' ? <Outlet /> : <Navigate to="/" replace />;
}
