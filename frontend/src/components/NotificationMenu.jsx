import { useState } from 'react';
import {
  Avatar, Badge, Box, Button, IconButton, Menu, MenuItem, Tooltip, Typography,
} from '@mui/material';
import { Bell, CheckCheck, Megaphone } from 'lucide-react';
import { EmptyState, LoadingState } from './ui/States';
import { useNavigate } from 'react-router-dom';
import {
  useNotificationAction, useNotifications, useUnreadNotifications,
} from '../hooks/useNotifications';
import { formatRelative } from '../utils/time';
import ReportedContentDialog from './report/ReportedContentDialog';

// Where clicking a notification goes, from the backend's targetType / targetId
const linkOf = (n) => {
  if (n.type === 'FRIEND_REQUEST') return '/friends?tab=incoming';
  switch (n.targetType) {
    case 'POST': return `/posts/${n.targetId}`;
    // "muốn tham gia nhóm" goes to the owner's requests tab; other group notifications to the group
    case 'GROUP': return `/groups/${n.targetId}${n.content?.startsWith('muốn tham gia') ? '?tab=requests' : ''}`;
    case 'USER': return `/users/${n.targetId}`;
    // REPORT_RESULT points at the reporter's own report and opens ReportedContentDialog, which asks the
    // backend on every click whether the content can still be opened. (Older REPORT_RESULT rows may
    // still point at POST/GROUP/USER and are handled by the cases above.)
    case 'REPORT': return null;
    default: return n.actor ? `/users/${n.actor.id}` : null;
  }
};

export default function NotificationMenu() {
  const navigate = useNavigate();
  const [anchor, setAnchor] = useState(null);
  const [reportId, setReportId] = useState(null);       // report whose content is open in the dialog
  const { data: unread = 0 } = useUnreadNotifications();
  const list = useNotifications(!!anchor);
  const action = useNotificationAction();
  const items = list.data?.pages.flatMap((p) => p.items) ?? [];

  const open = (n) => {
    setAnchor(null);
    if (!n.read) action.mutate(n.id);
    if (n.targetType === 'REPORT') { setReportId(n.targetId); return; }
    const link = linkOf(n);
    if (link) navigate(link);
  };

  return (
    <>
      <Tooltip title="Thông báo">
        <IconButton aria-label={unread > 0 ? `Thông báo, ${unread} chưa đọc` : 'Thông báo'}
                    onClick={(e) => setAnchor(e.currentTarget)}
                    sx={{ color: anchor ? 'primary.dark' : 'secondary.main', bgcolor: anchor ? 'action.selected' : undefined }}>
          <Badge color="error" badgeContent={unread} max={99}><Bell size={21} /></Badge>
        </IconButton>
      </Tooltip>

      <Menu anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)}
            anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
            transformOrigin={{ vertical: 'top', horizontal: 'right' }}
            slotProps={{ paper: { sx: { width: 400, maxWidth: 'calc(100vw - 24px)', maxHeight: 520 } } }}>
        <Box sx={{ px: 1.5, pt: 0.75, pb: 1, display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <Typography variant="h6" component="h2">Thông báo</Typography>
          <Button size="small" startIcon={<CheckCheck size={16} />} disabled={unread === 0}
                  onClick={() => action.mutate(null)}>
            Đánh dấu đã đọc
          </Button>
        </Box>

        {list.isLoading && <LoadingState compact />}
        {!list.isLoading && items.length === 0 && (
          <EmptyState compact icon={Bell} title="Chưa có thông báo nào"
                      description="Lượt thích, bình luận và lời mời kết bạn sẽ xuất hiện ở đây." />
        )}

        {items.map((n) => (
          <MenuItem key={n.id} onClick={() => open(n)}
                    sx={{ whiteSpace: 'normal', alignItems: 'flex-start', gap: 1.5, py: 1.25, mb: 0.25,
                          bgcolor: n.read ? 'transparent' : 'surface.sage',
                          '&:hover': { bgcolor: n.read ? 'action.hover' : 'surface.sageHover' } }}>
            {/* System notifications (warnings, report results) have no actor: show a bell instead of an empty circle */}
            <Avatar src={n.actor?.avatarUrl || undefined}
                    sx={{ width: 42, height: 42, mt: 0.25,
                          ...(!n.actor && { bgcolor: 'secondary.main', color: 'common.white' }) }}>
              {n.actor ? n.actor.fullName?.[0] : <Megaphone size={20} />}
            </Avatar>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              {/* The backend's text starts with the action ("đã thích bài viết của bạn"), so put the actor's name first */}
              <Typography variant="body2" sx={{ color: 'text.primary', fontWeight: n.read ? 400 : 500, overflowWrap: 'anywhere' }}>
                {n.actor ? <><Box component="b" sx={{ color: 'secondary.main', fontWeight: 700 }}>{n.actor.fullName}</Box> {n.content}</> : n.content}
              </Typography>
              <Typography variant="caption" sx={{ color: n.read ? 'text.secondary' : 'primary.dark', fontWeight: n.read ? 400 : 600 }}>
                {formatRelative(n.createdAt)}
              </Typography>
            </Box>
            {!n.read && (
              <Box aria-label="Chưa đọc" sx={{ width: 9, height: 9, borderRadius: '50%', bgcolor: 'primary.main',
                                              flexShrink: 0, alignSelf: 'center' }} />
            )}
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

      <ReportedContentDialog reportId={reportId} onClose={() => setReportId(null)} />
    </>
  );
}
