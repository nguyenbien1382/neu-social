import { useState } from 'react';
import {
  Badge, Box, Button, IconButton, List, ListItemAvatar, ListItemButton, ListItemText, Tooltip, Typography,
} from '@mui/material';
import { MessagesSquare, SquarePen } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { useConversations } from '../../hooks/useChat';
import { useAuth } from '../../context/AuthContext';
import { EmptyState, LoadingState } from '../ui/States';
import NewGroupChatDialog from './NewGroupChatDialog';
import ChatAvatar from './ChatAvatar';

export default function ConversationList({ activeId }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const conversationQuery = useConversations();
  const { data: conversations = [], isLoading } = conversationQuery;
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

      {isLoading && <LoadingState compact />}
      {!isLoading && conversations.length === 0 && (
        <EmptyState compact icon={MessagesSquare} title="Chưa có cuộc trò chuyện nào"
                    description="Mở trang cá nhân của một người bạn và chọn “Nhắn tin” để bắt đầu." />
      )}

      <List disablePadding sx={{ p: 0.75 }}>
        {conversations.map((c) => {
          const last = c.lastMessage;
          const unread = c.unreadCount > 0;
          const prefix = !last ? '' : last.senderId === user.id ? 'Bạn: '
            : c.type === 'GROUP' ? `${last.senderName}: ` : '';
          return (
            <ListItemButton key={c.id} selected={c.id === activeId}
                            onClick={() => navigate(`/messages/${c.id}`)}
                            sx={{ borderRadius: 2.5, py: 1, mb: 0.25 }}>
              <ListItemAvatar sx={{ minWidth: 54 }}>
                <Badge color="error" badgeContent={c.muted ? 0 : c.unreadCount} max={99}>
                  <ChatAvatar conversation={c} size={42} />
                </Badge>
              </ListItemAvatar>
              <ListItemText
                primary={c.name}
                secondary={last ? prefix + last.text : 'Chưa có tin nhắn'}
                slotProps={{
                  primary: { noWrap: true, sx: { fontWeight: unread ? 700 : 600, color: 'secondary.main' } },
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
