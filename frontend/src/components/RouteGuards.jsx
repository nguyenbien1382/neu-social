import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import FullPageLoader from './ui/FullPageLoader';

function safeRedirectTarget(from) {
  if (!from?.pathname || !from.pathname.startsWith('/') || from.pathname.startsWith('//')) return '/';
  return `${from.pathname}${from.search ?? ''}${from.hash ?? ''}`;
}

// Only for logged-in users
export function ProtectedRoute() {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <FullPageLoader />;
  return user ? <Outlet /> : <Navigate to="/login" state={{ from: location }} replace />;
}

// Only for logged-out users (login, register...)
export function GuestRoute() {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <FullPageLoader />;
  return user ? <Navigate to={safeRedirectTarget(location.state?.from)} replace /> : <Outlet />;
}

// Only for admins (used from Phase 9)
export function AdminRoute() {
  const { user, loading } = useAuth();
  if (loading) return <FullPageLoader />;
  return user?.role === 'ADMIN' ? <Outlet /> : <Navigate to="/" replace />;
}
