import { lazy, useState } from 'react';
import {
  Avatar, Badge, Box, Button, ButtonBase, IconButton, Popover, Tooltip, Typography,
} from '@mui/material';
import { Bell, CheckCheck, Megaphone, Settings } from 'lucide-react';
import { stripMarkup } from '../utils/richText';
import { EmptyState, ErrorState, LoadingState } from './ui/States';
import { useNavigate } from 'react-router-dom';
import {
  useNotificationAction, useNotifications, useUnreadNotifications,
} from '../hooks/useNotifications';
import RelativeTime from './ui/RelativeTime';
import LoadOnOpen from './ui/LoadOnOpen';

const ReportedContentDialog = lazy(() => import('./report/ReportedContentDialog'));

// Where clicking a notification goes, from the backend's targetType / targetId
const linkOf = (n) => {
  if (n.type === 'FRIEND_REQUEST') return '/friends?tab=incoming';
  // Mentions and accepted answers point at the post (or a comment on it); postId is filled for both
  if ((n.type === 'MENTION' || n.type === 'ANSWER_ACCEPTED') && (n.postId ?? n.targetId)) {
    return `/posts/${n.postId ?? n.targetId}`;
  }
  switch (n.targetType) {
    case 'POST': return `/posts/${n.postId ?? n.targetId}`;
    case 'COMMENT': return n.postId ? `/posts/${n.postId}` : null;       // e.g. someone liked your comment
    case 'CONVERSATION': return `/messages/${n.targetId}`;              // warning about a hidden message
    // Join requests -> requests tab, deadlines -> deadlines tab, other group notifications -> group page
    case 'GROUP': {
      const tab = n.content?.startsWith('muốn tham gia') ? '?tab=requests'
        : n.content?.startsWith('đã thêm hạn chót') ? '?tab=deadlines'
          : '';
      return `/groups/${n.targetId}${tab}`;
    }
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

      <Popover anchorEl={anchor} open={!!anchor} onClose={() => setAnchor(null)}
               anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
               transformOrigin={{ vertical: 'top', horizontal: 'right' }}
               slotProps={{ paper: { sx: { width: 400, maxWidth: 'calc(100dvw - 24px)', maxHeight: 520, p: 0.75, mt: 0.75 } } }}>
        <Box sx={{ px: 1.5, pt: 0.75, pb: 1, display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <Typography variant="h6" component="h2">Thông báo</Typography>
          <Box sx={{ display: 'flex', alignItems: 'center' }}>
            <Button size="small" startIcon={<CheckCheck size={16} />} disabled={unread === 0}
                    onClick={() => action.mutate(null)}>
              Đánh dấu đã đọc
            </Button>
            <Tooltip title="Cài đặt thông báo">
              <IconButton size="small" aria-label="Cài đặt thông báo"
                          onClick={() => { setAnchor(null); navigate('/settings?section=notifications'); }}>
                <Settings size={17} />
              </IconButton>
            </Tooltip>
          </Box>
        </Box>

        {list.isLoading && <LoadingState compact />}
        {list.isError && <ErrorState compact error={list.error} onRetry={() => list.refetch()} />}
        {!list.isLoading && !list.isError && items.length === 0 && (
          <EmptyState compact icon={Bell} title="Chưa có thông báo nào"
                      description="Lượt thích, bình luận và lời mời kết bạn sẽ xuất hiện ở đây." />
        )}

        {items.map((n) => (
          <ButtonBase key={n.id} onClick={() => open(n)}
                      sx={{ width: '100%', textAlign: 'left', display: 'flex', alignItems: 'flex-start', gap: 1.5,
                            px: 1.5, py: 1.25, mb: 0.25, borderRadius: 2,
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
              {/* Unread likes / comments / shares / follows on the same target are merged into one row */}
              <Typography variant="body2" sx={{ color: 'text.primary', fontWeight: n.read ? 400 : 500, overflowWrap: 'anywhere' }}>
                {n.actor ? (
                  <>
                    <Box component="b" sx={{ color: 'secondary.main', fontWeight: 700 }}>{n.actor.fullName}</Box>
                    {n.actorCount > 1 && <> và <b>{n.actorCount - 1} người khác</b></>}
                    {' '}{stripMarkup(n.content)}
                  </>
                ) : stripMarkup(n.content)}
              </Typography>
              <Typography variant="caption" sx={{ color: n.read ? 'text.secondary' : 'primary.dark', fontWeight: n.read ? 400 : 600 }}>
                <RelativeTime value={n.createdAt} />
              </Typography>
            </Box>
            {!n.read && (
              <>
                <Box component="span" className="visually-hidden">Chưa đọc</Box>
                <Box aria-hidden="true" sx={{ width: 9, height: 9, borderRadius: '50%', bgcolor: 'primary.main',
                                              flexShrink: 0, alignSelf: 'center' }} />
              </>
            )}
          </ButtonBase>
        ))}

        {list.hasNextPage && (
          <Box sx={{ textAlign: 'center', py: 1 }}>
            <Button size="small" onClick={() => list.fetchNextPage()} disabled={list.isFetchingNextPage}>
              Xem thêm
            </Button>
          </Box>
        )}
      </Popover>

      <LoadOnOpen open={reportId != null}>
        <ReportedContentDialog reportId={reportId} onClose={() => setReportId(null)} />
      </LoadOnOpen>
    </>
  );
}
