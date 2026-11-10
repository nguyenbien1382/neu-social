import { Navigate, Outlet } from 'react-router-dom';
import { Box, CircularProgress } from '@mui/material';
import { useAuth } from '../context/AuthContext';

function Loading() {
  return (
    <Box sx={{ display: 'flex', justifyContent: 'center', mt: 10 }}>
      <CircularProgress />
    </Box>
  );
}

// Only for logged-in users
export function ProtectedRoute() {
  const { user, loading } = useAuth();
  if (loading) return <Loading />;
  return user ? <Outlet /> : <Navigate to="/login" replace />;
}

// Only for logged-out users (login, register...)
export function GuestRoute() {
  const { user, loading } = useAuth();
  if (loading) return <Loading />;
  return user ? <Navigate to="/" replace /> : <Outlet />;
}

// Only for admins (used from Phase 9)
export function AdminRoute() {
  const { user, loading } = useAuth();
  if (loading) return <Loading />;
  return user?.role === 'ADMIN' ? <Outlet /> : <Navigate to="/" replace />;
}