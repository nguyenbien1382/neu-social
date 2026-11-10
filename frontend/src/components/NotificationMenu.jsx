import { useState } from 'react';
import {
  Avatar, Badge, Box, Button, IconButton, ListItemAvatar, ListItemText, Menu, MenuItem, Tooltip, Typography,
} from '@mui/material';
import NotificationsIcon from '@mui/icons-material/Notifications';
import { useNavigate } from 'react-router-dom';
import {
  useNotificationAction, useNotifications, useUnreadNotifications,
} from '../hooks/useNotifications';
import { formatRelative } from '../utils/time';

// Where clicking a notification goes, from the backend's targetType / targetId
const linkOf = (n) => {
  if (n.type === 'FRIEND_REQUEST') return '/friends?tab=incoming';
  switch (n.targetType) {
    case 'POST': return `/posts/${n.targetId}`;
    // "muốn tham gia nhóm" goes to the owner's requests tab; other group notifications to the group
    case 'GROUP': return `/groups/${n.targetId}${n.content?.startsWith('muốn tham gia') ? '?tab=requests' : ''}`;
    case 'USER': return `/users/${n.targetId}`;
    default: return n.actor ? `/users/${n.actor.id}` : null;
  }
};

export default function NotificationMenu() {
  const navigate = useNavigate();
  const [anchor, setAnchor] = useState(null);
  const { data: unread = 0 } = useUnreadNotifications();
  const list = useNotifications(!!anchor);
  const action = useNotificationAction();
  const items = list.data?.pages.flatMap((p) => p.items) ?? [];

  const open = (n) => {
    setAnchor(null);
    if (!n.read) action.mutate(n.id);
    const link = linkOf(n);
    if (link) navigate(link);
  };

  return (
    <>
      <Tooltip title="Thông báo">
        <IconButton color="inherit" onClick={(e) => setAnchor(e.currentTarget)}>
          <Badge color="error" badgeContent={unread}><NotificationsIcon /></Badge>
        </IconButton>
      </Tooltip>

      <Menu anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)}
            slotProps={{ paper: { sx: { width: 380, maxHeight: 480 } } }}>
        <Box sx={{ px: 2, py: 1, display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <Typography variant="subtitle1">Thông báo</Typography>
          <Button size="small" disabled={unread === 0} onClick={() => action.mutate(null)}>
            Đánh dấu tất cả đã đọc
          </Button>
        </Box>

        {!list.isLoading && items.length === 0 && (
          <Typography color="text.secondary" sx={{ px: 2, py: 1 }}>Chưa có thông báo nào</Typography>
        )}

        {items.map((n) => (
          <MenuItem key={n.id} onClick={() => open(n)}
                    sx={{ whiteSpace: 'normal', bgcolor: n.read ? 'inherit' : 'action.hover' }}>
            <ListItemAvatar>
              <Avatar src={n.actor?.avatarUrl || undefined}>{n.actor?.fullName?.[0]}</Avatar>
            </ListItemAvatar>
            <ListItemText
              // The backend's text starts with the action ("đã thích bài viết của bạn"), so put the actor's name first
              primary={n.actor ? <><b>{n.actor.fullName}</b> {n.content}</> : n.content}
              secondary={formatRelative(n.createdAt)}
              slotProps={{ primary: { variant: 'body2', sx: { fontWeight: n.read ? 400 : 600 } } }}
            />
          </MenuItem>
        ))}

        {list.hasNextPage && (
          <Box sx={{ textAlign: 'center', py: 1 }}>
            <Button size="small" onClick={() => list.fetchNextPage()} disabled={list.isFetchingNextPage}>
              Xem thêm
            </Button>
          </Box>
        )}
      </Menu>
    </>
  );
}
