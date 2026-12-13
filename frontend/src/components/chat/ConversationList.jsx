import { useState } from 'react';
import {
  Badge, Box, Button, IconButton, List, ListItemAvatar, ListItemButton, ListItemText, Tab, Tabs, Tooltip, Typography,
} from '@mui/material';
import { BellOff, Inbox, MessagesSquare, SquarePen } from 'lucide-react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useConversations, useRequestCount } from '../../hooks/useChat';
import { useAuth } from '../../context/AuthContext';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import NewGroupChatDialog from './NewGroupChatDialog';
import ChatAvatar from './ChatAvatar';

export default function ConversationList({ activeId }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const requests = searchParams.get('box') === 'requests';      // "Tin nhắn chờ": chats from non-friends
  const conversationQuery = useConversations(requests);
  const { data: conversations = [], isLoading } = conversationQuery;
  const { data: requestCount = 0 } = useRequestCount();
  const [creating, setCreating] = useState(false);

  return (
    <>
      <Box sx={{ pl: 2, pr: 1, py: 1.25, display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                 position: 'sticky', top: 0, zIndex: 1, bgcolor: 'background.paper',
                 borderBottom: 1, borderColor: 'divider' }}>
        <Typography variant="h6" component="h1">Tin nhắn</Typography>
        <Tooltip title="Tạo nhóm chat">
          <IconButton aria-label="Tạo nhóm chat" onClick={() => setCreating(true)} sx={{ color: 'primary.dark' }}>
            <SquarePen size={20} />
          </IconButton>
        </Tooltip>
      </Box>

      <Tabs value={requests ? 'requests' : 'inbox'} variant="fullWidth"
            onChange={(_, v) => setSearchParams(v === 'requests' ? { box: 'requests' } : {}, { replace: true })}
            sx={{ minHeight: 40, borderBottom: 1, borderColor: 'divider', '& .MuiTab-root': { minHeight: 40, py: 0.5 } }}>
        <Tab value="inbox" label="Hộp thư" />
        <Tab value="requests" label={requestCount > 0
          ? <Badge color="error" badgeContent={requestCount} max={99} sx={{ pr: 1.75 }}>Tin nhắn chờ</Badge>
          : 'Tin nhắn chờ'} />
      </Tabs>

      {isLoading && <LoadingState compact />}
      {conversationQuery.isError && (
        <ErrorState compact error={conversationQuery.error} onRetry={() => conversationQuery.refetch()} />
      )}
      {!isLoading && !conversationQuery.isError && conversations.length === 0 && (requests ? (
        <EmptyState compact icon={Inbox} title="Không có tin nhắn chờ"
                    description="Tin nhắn từ người chưa là bạn bè sẽ nằm ở đây cho đến khi bạn chấp nhận." />
      ) : (
        <EmptyState compact icon={MessagesSquare} title="Chưa có cuộc trò chuyện nào"
                    description="Mở trang cá nhân của một người bạn và chọn “Nhắn tin” để bắt đầu." />
      ))}

      <List disablePadding sx={{ p: 0.75 }}>
        {conversations.map((c) => {
          const last = c.lastMessage;
          const unread = c.unreadCount > 0;
          const prefix = !last ? '' : last.senderId === user?.id ? 'Bạn: '
            : c.type === 'GROUP' ? `${last.senderName}: ` : '';
          return (
            <ListItemButton key={c.id} selected={c.id === activeId}
                            onClick={() => navigate(`/messages/${c.id}${requests ? '?box=requests' : ''}`)}
                            sx={{ borderRadius: 2.5, py: 1, mb: 0.25 }}>
              <ListItemAvatar sx={{ minWidth: 54 }}>
                <Badge color="error" badgeContent={c.muted ? 0 : c.unreadCount} max={99}>
                  <ChatAvatar conversation={c} size={42} />
                </Badge>
              </ListItemAvatar>
              <ListItemText
                primary={(
                  <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.5, minWidth: 0 }}>
                    <Box component="span" sx={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', minWidth: 0 }}>
                      {c.name}
                    </Box>
                    {c.muted && (
                      <Tooltip title="Đã tắt thông báo">
                        <Box component="span" aria-label="Đã tắt thông báo"
                             sx={{ display: 'inline-flex', color: 'text.secondary', flexShrink: 0 }}>
                          <BellOff size={14} aria-hidden="true" />
                        </Box>
                      </Tooltip>
                    )}
                  </Box>
                )}
                secondary={last ? prefix + last.text : 'Chưa có tin nhắn'}
                slotProps={{
                  primary: { component: 'div', sx: { fontWeight: unread ? 700 : 600, color: 'secondary.main' } },
                  // The preview line is bold and darker too, so the whole row stands out
                  secondary: { noWrap: true, variant: 'body2',
                               sx: unread ? { fontWeight: 600, color: 'text.primary' } : undefined },
                }}
              />
            </ListItemButton>
          );
        })}
      </List>
      {conversationQuery.hasNextPage && (
        <Box sx={{ textAlign: 'center', pb: 1.5 }}>
          <Button size="small" onClick={() => conversationQuery.fetchNextPage()}
                  disabled={conversationQuery.isFetchingNextPage}>
            {conversationQuery.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}

      <NewGroupChatDialog open={creating} onClose={() => setCreating(false)} />
    </>
  );
}
