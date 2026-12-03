import { lazy, Suspense, useState } from 'react';
import { Link as RouterLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  AppBar, Avatar, Badge, BottomNavigation, BottomNavigationAction, Box, Button, ButtonBase, Divider, Fab,
  ListItemIcon, Menu, MenuItem, Paper, Toolbar, Tooltip, Typography,
} from '@mui/material';
import {
  BookOpen, CircleHelp, House, LogOut, MessagesSquare, Pencil, School, Settings, ShieldCheck, SquarePen, UserRound,
  Users,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useIncomingCount } from '../hooks/useSocial';
import { useUnreadConversations } from '../hooks/useChat';
import NotificationMenu from '../components/NotificationMenu';
import LoadOnOpen from '../components/ui/LoadOnOpen';
import ErrorBoundary from '../components/ErrorBoundary';

const PostComposerDialog = lazy(() => import('../components/post/PostComposerDialog'));
import SearchBox from '../components/search/SearchBox';
import BrandMark from '../components/ui/BrandMark';
import { LoadingState } from '../components/ui/States';

const BAR_HEIGHT = 64;
const SIDEBAR_WIDTH = 232;
const PAGE_WIDTH = 1280;
const GUTTER = { xs: 1.5, sm: 3 };

/** One destination of the desktop sidebar. The active one gets a sage pill and a teal marker. */
function NavItem({ item, active }) {
  const { icon: Icon, label, to, badge } = item;
  return (
    <ButtonBase component={RouterLink} to={to} aria-current={active ? 'page' : undefined}
                sx={{
                  position: 'relative', width: '100%', justifyContent: 'flex-start', gap: 1.5,
                  px: 1.5, py: 1.15, borderRadius: '12px', fontSize: '0.9375rem',
                  fontWeight: active ? 700 : 500,
                  color: active ? 'secondary.main' : 'text.primary',
                  bgcolor: active ? 'surface.sage' : 'transparent',
                  transition: 'background-color 160ms, color 160ms',
                  '&:hover': { bgcolor: active ? 'surface.sage' : 'action.hover' },
                  '& .lucide': { color: active ? 'primary.dark' : 'text.secondary' },
                  '&::before': {
                    content: '""', position: 'absolute', left: -12, top: 10, bottom: 10, width: 3,
                    borderRadius: 3, bgcolor: 'primary.main',
                    opacity: active ? 1 : 0, transition: 'opacity 160ms',
                  },
                }}>
      <Icon size={20} />
      <Box component="span" sx={{ flex: 1, textAlign: 'left' }}>{label}</Box>
      {badge > 0 && (
        <Box component="span"
             sx={{ minWidth: 20, height: 20, px: 0.75, borderRadius: 10, display: 'grid', placeItems: 'center',
                   fontSize: '0.6875rem', fontWeight: 700, color: 'common.white', bgcolor: 'error.light' }}>
          {badge > 99 ? '99+' : badge}
          <Box component="span" className="visually-hidden"> mục mới</Box>
        </Box>
      )}
    </ButtonBase>
  );
}

export default function MainLayout() {
  const { user, logout } = useAuth();
  const { data: incomingCount = 0 } = useIncomingCount();
  const { data: unreadChats = 0 } = useUnreadConversations();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [anchorEl, setAnchorEl] = useState(null);
  const [composerOpen, setComposerOpen] = useState(false);
  // On the chat screen the floating button would cover the message box on phones
  const showFab = !pathname.startsWith('/messages');

  const handleMenuClose = () => setAnchorEl(null);
  const go = (path) => () => { handleMenuClose(); navigate(path); };

  const handleLogout = () => {
    handleMenuClose();
    logout();
    navigate('/login', { replace: true });
  };

  const profilePath = `/users/${user?.id}`;
  const navItems = [
    { key: 'home', label: 'Bảng tin', icon: House, to: '/',
      active: pathname === '/' || pathname.startsWith('/posts') || pathname.startsWith('/search')
        || pathname.startsWith('/hashtags') },
    // With requests waiting, go straight to them (as the old toolbar button did)
    { key: 'friends', label: 'Bạn bè', icon: Users, to: incomingCount > 0 ? '/friends?tab=incoming' : '/friends',
      active: pathname.startsWith('/friends'), badge: incomingCount },
    { key: 'groups', label: 'Nhóm học tập', short: 'Nhóm', icon: School, to: '/groups',
      active: pathname.startsWith('/groups') },
    // Desktop sidebar only; on phones these two live in the account menu (the bottom bar keeps 5 items)
    { key: 'questions', label: 'Hỏi đáp', icon: CircleHelp, to: '/questions', desktopOnly: true,
      active: pathname.startsWith('/questions') },
    { key: 'courses', label: 'Học phần', icon: BookOpen, to: '/courses', desktopOnly: true,
      active: pathname.startsWith('/courses') },
    { key: 'messages', label: 'Tin nhắn', icon: MessagesSquare, to: '/messages',
      active: pathname.startsWith('/messages'), badge: unreadChats },
    { key: 'profile', label: 'Trang cá nhân', short: 'Cá nhân', icon: UserRound, to: profilePath,
      active: pathname === profilePath || pathname.startsWith('/profile') },
  ];
  const activeKey = navItems.find((i) => i.active)?.key ?? false;

  return (
    <Box sx={{ minHeight: '100dvh', pb: { xs: 'calc(60px + env(safe-area-inset-bottom))', md: 0 } }}>
      <Box component="a" href="#main-content" className="visually-hidden skip-link">
        Chuyển đến nội dung chính
      </Box>
      <AppBar position="sticky">
        <Toolbar disableGutters
                 sx={{ minHeight: `${BAR_HEIGHT}px !important`, width: '100%', maxWidth: PAGE_WIDTH, mx: 'auto',
                       px: GUTTER, gap: { xs: 1, sm: 2 } }}>
          {/* Same width as the sidebar, so the search box lines up with the content column */}
          <Box sx={{ width: { md: SIDEBAR_WIDTH }, flexShrink: 0, display: 'flex' }}>
            <BrandMark hideTextOnMobile />
          </Box>

          <SearchBox />

          <Box sx={{ flexGrow: 1 }} />

          <NotificationMenu />

          <Tooltip title="Tài khoản">
            <ButtonBase onClick={(e) => setAnchorEl(e.currentTarget)} aria-label="Tài khoản"
                        aria-haspopup="menu" aria-expanded={Boolean(anchorEl)}
                        sx={{ borderRadius: '50%', p: '2px', border: 2,
                              borderColor: anchorEl ? 'primary.main' : 'transparent',
                              transition: 'border-color 160ms', '&:hover': { borderColor: 'divider' } }}>
              <Avatar src={user?.avatarUrl ?? undefined} sx={{ width: 36, height: 36 }}>
                {user?.fullName?.[0]}
              </Avatar>
            </ButtonBase>
          </Tooltip>
          <Menu anchorEl={anchorEl} open={Boolean(anchorEl)} onClose={handleMenuClose}
                anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
                transformOrigin={{ vertical: 'top', horizontal: 'right' }}
                slotProps={{ paper: { sx: { width: 260 } } }}>
            <Box sx={{ px: 1.5, pt: 1, pb: 1.25, display: 'flex', alignItems: 'center', gap: 1.5 }}>
              <Avatar src={user?.avatarUrl ?? undefined} sx={{ width: 40, height: 40 }}>
                {user?.fullName?.[0]}
              </Avatar>
              <Box sx={{ minWidth: 0 }}>
                <Typography variant="subtitle2" component="div" noWrap>{user?.fullName}</Typography>
                <Typography variant="caption" color="text.secondary" noWrap component="div">{user?.email}</Typography>
              </Box>
            </Box>
            <Divider sx={{ mb: 0.75 }} />
            <MenuItem onClick={go(profilePath)}>
              <ListItemIcon><UserRound size={18} /></ListItemIcon>
              Trang cá nhân
            </MenuItem>
            <MenuItem onClick={go('/profile/edit')}>
              <ListItemIcon><Pencil size={18} /></ListItemIcon>
              Chỉnh sửa hồ sơ
            </MenuItem>
            <MenuItem onClick={go('/settings')}>
              <ListItemIcon><Settings size={18} /></ListItemIcon>
              Cài đặt
            </MenuItem>
            {/* Not in the phone's bottom bar, so reachable from here */}
            <MenuItem onClick={go('/questions')} sx={{ display: { md: 'none' } }}>
              <ListItemIcon><CircleHelp size={18} /></ListItemIcon>
              Hỏi đáp
            </MenuItem>
            <MenuItem onClick={go('/courses')} sx={{ display: { md: 'none' } }}>
              <ListItemIcon><BookOpen size={18} /></ListItemIcon>
              Học phần
            </MenuItem>
            {user?.role === 'ADMIN' && (
              <MenuItem onClick={go('/admin')}>
                <ListItemIcon><ShieldCheck size={18} /></ListItemIcon>
                Quản trị
              </MenuItem>
            )}
            <Divider sx={{ my: '6px !important' }} />
            <MenuItem onClick={handleLogout} sx={{ color: 'error.main' }}>
              <ListItemIcon sx={{ color: 'inherit' }}><LogOut size={18} /></ListItemIcon>
              Đăng xuất
            </MenuItem>
          </Menu>
        </Toolbar>
      </AppBar>

      <Box sx={{ maxWidth: PAGE_WIDTH, mx: 'auto', px: GUTTER, display: 'flex', alignItems: 'flex-start', gap: 3 }}>
        {/* Desktop navigation */}
        <Box component="nav" aria-label="Điều hướng chính"
             sx={{ display: { xs: 'none', md: 'flex' }, flexDirection: 'column', gap: 0.5,
                   width: SIDEBAR_WIDTH + 12, pl: 1.5, ml: -1.5, flexShrink: 0, position: 'sticky', top: BAR_HEIGHT, py: 3,
                   height: `calc(100dvh - ${BAR_HEIGHT}px)`, overflowY: 'auto' }}>
          {navItems.map((item) => <NavItem key={item.key} item={item} active={item.active} />)}
          {user?.role === 'ADMIN' && (
            <NavItem item={{ label: 'Quản trị', icon: ShieldCheck, to: '/admin' }} active={false} />
          )}

          {/* Pinned to the bottom of the sidebar */}
          <Button variant="contained" size="large" fullWidth startIcon={<SquarePen size={18} />}
                  onClick={() => setComposerOpen(true)} sx={{ mt: 'auto', flexShrink: 0 }}>
            Tạo bài viết
          </Button>
          <Typography variant="caption" color="text.secondary" sx={{ mt: 1.5, px: 1.5 }}>
            NEU Social · Mạng xã hội dành cho sinh viên
          </Typography>
        </Box>

        <Box component="main" id="main-content" tabIndex={-1}
             sx={{ flex: 1, minWidth: 0, py: { xs: 2, md: 3 }, '&:focus': { outline: 'none' } }}>
          <ErrorBoundary resetKey={pathname}>
            <Suspense fallback={<LoadingState />}>
              <Outlet />
            </Suspense>
          </ErrorBoundary>
        </Box>
      </Box>

      {/* Mobile: the sidebar is hidden, so the button floats bottom-left, above the bottom navigation */}
      {showFab && (
        <Fab color="primary" aria-label="Tạo bài viết" onClick={() => setComposerOpen(true)}
             sx={{ display: { xs: 'flex', md: 'none' }, position: 'fixed', left: 16,
                   bottom: 'calc(72px + env(safe-area-inset-bottom))', zIndex: 'speedDial' }}>
          <SquarePen size={22} />
        </Fab>
      )}
      <LoadOnOpen open={composerOpen}>
        <PostComposerDialog open={composerOpen} onClose={() => setComposerOpen(false)} />
      </LoadOnOpen>

      {/* Mobile navigation */}
      <Paper component="nav" aria-label="Điều hướng chính" square elevation={0}
             sx={{ display: { xs: 'block', md: 'none' }, position: 'fixed', left: 0, right: 0, bottom: 0,
                   zIndex: 'appBar', borderTop: 1, borderColor: 'divider',
                   bgcolor: 'surface.glass', backdropFilter: 'blur(12px)',
                   pb: 'env(safe-area-inset-bottom)' }}>
        <BottomNavigation showLabels value={navItems.some((i) => i.key === activeKey && !i.desktopOnly) ? activeKey : false}>
          {navItems.filter((i) => !i.desktopOnly).map(({ key, label, short, icon: Icon, to, badge }) => (
            <BottomNavigationAction
              key={key} value={key} component={RouterLink} to={to} label={short ?? label}
              aria-current={activeKey === key ? 'page' : undefined}
              icon={<Badge color="error" badgeContent={badge} max={99}><Icon size={22} /></Badge>}
            />
          ))}
        </BottomNavigation>
      </Paper>
    </Box>
  );
}
