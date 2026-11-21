import { Suspense } from 'react';
import { Link as RouterLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { Box, ButtonBase, Divider, Typography } from '@mui/material';
import { ArrowLeft, BookOpen, ChartColumn, FileText, Flag, LayoutDashboard, LogOut, School, ScrollText, UserRoundCog } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useDashboard } from '../hooks/useAdmin';
import BrandMark from '../components/ui/BrandMark';
import ErrorBoundary from '../components/ErrorBoundary';
import { LoadingState } from '../components/ui/States';

const NAV = [
  ['/admin', 'Tổng quan', LayoutDashboard],
  ['/admin/statistics', 'Thống kê', ChartColumn],
  ['/admin/reports', 'Báo cáo vi phạm', Flag],
  ['/admin/accounts', 'Tài khoản', UserRoundCog],
  ['/admin/posts', 'Bài viết', FileText],
  ['/admin/groups', 'Nhóm học tập', School],
  ['/admin/catalog', 'Danh mục', BookOpen],
  ['/admin/logs', 'Nhật ký quản trị', ScrollText],
];

/** A row of the navy admin sidebar. On phones the sidebar turns into a horizontal strip of these. */
function AdminNavItem({ icon: Icon, label, active, badge, ...props }) {
  return (
    <ButtonBase {...props} aria-current={active ? 'page' : undefined}
                sx={{ justifyContent: 'flex-start', gap: 1.5, px: 1.5, py: 1.1, borderRadius: '10px',
                      flexShrink: 0, whiteSpace: 'nowrap', fontSize: '0.9rem', fontWeight: active ? 700 : 500,
                      width: { md: '100%' },
                      color: active ? 'onNavy.primary' : 'onNavy.secondary',
                      bgcolor: active ? 'onNavy.selected' : 'transparent',
                      transition: 'background-color 160ms, color 160ms',
                      '&:hover': { bgcolor: active ? 'onNavy.selected' : 'onNavy.hover', color: 'onNavy.primary' },
                      '&.Mui-focusVisible': { outlineColor: (t) => t.palette.onNavy.primary },
                      '& .lucide': { color: active ? 'primary.light' : 'inherit' } }}>
      <Icon size={19} />
      <Box component="span" sx={{ flex: { md: 1 }, textAlign: 'left' }}>{label}</Box>
      {badge > 0 && (
        <Box component="span"
             sx={{ minWidth: 20, height: 20, px: 0.75, borderRadius: 10, display: 'grid', placeItems: 'center',
                   fontSize: '0.6875rem', fontWeight: 700, color: 'common.white', bgcolor: 'error.light' }}>
          {badge > 99 ? '99+' : badge}
          <Box component="span" className="visually-hidden"> báo cáo chờ xử lý</Box>
        </Box>
      )}
    </ButtonBase>
  );
}

export default function AdminLayout() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const { data } = useDashboard();
  const pending = data?.totals.pendingReports ?? 0;

  return (
    <Box sx={{ display: 'flex', flexDirection: { xs: 'column', md: 'row' }, minHeight: '100dvh' }}>
      <Box component="a" href="#admin-main-content" className="visually-hidden skip-link">
        Chuyển đến nội dung chính
      </Box>
      <Box component="nav" aria-label="Điều hướng quản trị"
           sx={{ width: { md: 256 }, flexShrink: 0, bgcolor: 'secondary.main', color: 'common.white',
                 display: 'flex', flexDirection: 'column', p: { xs: 1.5, md: 2 },
                 position: 'sticky', top: 0, zIndex: 'appBar', height: { md: '100dvh' } }}>
        <Box sx={{ px: 0.5, pt: { md: 0.5 }, pb: { xs: 1.5, md: 2.5 }, display: 'flex', alignItems: 'center',
                   justifyContent: 'space-between', gap: 1 }}>
          <BrandMark light size={34} to="/admin" />
          <Typography variant="overline" sx={{ color: 'primary.light', lineHeight: 1 }}>Quản trị</Typography>
        </Box>

        <Box sx={{ display: 'flex', flexDirection: { xs: 'row', md: 'column' }, gap: 0.5,
                   overflowX: { xs: 'auto', md: 'visible' }, flex: { md: 1 }, pb: { xs: 0.5, md: 0 },
                   scrollbarWidth: 'none', '&::-webkit-scrollbar': { display: 'none' } }}>
          {NAV.map(([to, label, icon]) => (
            <AdminNavItem key={to} component={RouterLink} to={to} icon={icon} label={label}
                          active={pathname === to} badge={to === '/admin/reports' ? pending : 0} />
          ))}

          <Divider sx={{ my: 1, borderColor: 'onNavy.divider', display: { xs: 'none', md: 'block' },
                         mt: { md: 'auto' } }} />
          <AdminNavItem component={RouterLink} to="/" icon={ArrowLeft} label="Về trang chính" />
          <AdminNavItem icon={LogOut} label="Đăng xuất"
                        onClick={() => { logout(); navigate('/login', { replace: true }); }} />
        </Box>
      </Box>

      <Box component="main" id="admin-main-content" tabIndex={-1}
           sx={{ flex: 1, minWidth: 0, p: { xs: 2, md: 4 }, '&:focus': { outline: 'none' } }}>
        <Box sx={{ maxWidth: 1120, mx: 'auto' }}>
          <ErrorBoundary resetKey={pathname}>
            <Suspense fallback={<LoadingState />}>
              <Outlet />
            </Suspense>
          </ErrorBoundary>
        </Box>
      </Box>
    </Box>
  );
}
