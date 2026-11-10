import { useState } from 'react';
import { Link as RouterLink, Outlet, useNavigate } from 'react-router-dom';
import {
  AppBar, Avatar, Badge, Box, Container, IconButton,
  Menu, MenuItem, Toolbar, Tooltip, Typography,
} from '@mui/material';
import ChatIcon from '@mui/icons-material/Chat';
import PeopleIcon from '@mui/icons-material/People';
import GroupsIcon from '@mui/icons-material/Groups';
import { useAuth } from '../context/AuthContext';
import { useIncomingCount } from '../hooks/useSocial';
import { useUnreadConversations } from '../hooks/useChat';
import NotificationMenu from '../components/NotificationMenu';
import SearchBox from '../components/search/SearchBox';

export default function MainLayout() {
  const { user, logout } = useAuth();
  const { data: incomingCount = 0 } = useIncomingCount();
  const { data: unreadChats = 0 } = useUnreadConversations();
  const navigate = useNavigate();
  const [anchorEl, setAnchorEl] = useState(null);

  const handleMenuClose = () => setAnchorEl(null);

  const handleLogout = () => {
    handleMenuClose();
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <>
      <AppBar position="sticky">
        <Toolbar sx={{ gap: 2 }}>
          <Typography variant="h6" component={RouterLink} to="/"
                      sx={{ color: 'inherit', textDecoration: 'none', fontWeight: 700 }}>
            NEU Social
          </Typography>

          <SearchBox />

          <Box sx={{ flexGrow: 1 }} />

          <Tooltip title="Bạn bè">
            <IconButton color="inherit" component={RouterLink} to="/friends?tab=incoming">
              <Badge badgeContent={incomingCount} color="error">
                <PeopleIcon />
              </Badge>
            </IconButton>
          </Tooltip>

          <Tooltip title="Nhóm học tập">
            <IconButton color="inherit" component={RouterLink} to="/groups">
              <GroupsIcon />
            </IconButton>
          </Tooltip>

          <Tooltip title="Tin nhắn">
            <IconButton color="inherit" component={RouterLink} to="/messages">
              <Badge badgeContent={unreadChats} color="error">
                <ChatIcon />
              </Badge>
            </IconButton>
          </Tooltip>
          <NotificationMenu />

          <Tooltip title="Tài khoản">
            <IconButton onClick={(e) => setAnchorEl(e.currentTarget)} sx={{ p: 0 }}>
              <Avatar src={user?.avatarUrl ?? undefined}>
                {user?.fullName?.[0]}
              </Avatar>
            </IconButton>
          </Tooltip>
          <Menu anchorEl={anchorEl} open={Boolean(anchorEl)} onClose={handleMenuClose}>
            <MenuItem disabled>{user?.fullName}</MenuItem>
            <MenuItem
              onClick={() => {
                handleMenuClose();
                navigate(`/users/${user.id}`);
              }}
            >
              Trang cá nhân
            </MenuItem>
            <MenuItem onClick={handleLogout}>Đăng xuất</MenuItem>
          </Menu>
        </Toolbar>
      </AppBar>

      <Container maxWidth="md" sx={{ mt: 3, mb: 4 }}>
        <Outlet />
      </Container>
    </>
  );
}