import { useState } from 'react';
import {
  Badge, Box, Button, List, ListItemAvatar, ListItemButton, ListItemText, Typography,
} from '@mui/material';
import { useNavigate } from 'react-router-dom';
import { useConversations } from '../../hooks/useChat';
import { useAuth } from '../../context/AuthContext';
import NewGroupChatDialog from './NewGroupChatDialog';
import ChatAvatar from './ChatAvatar';

export default function ConversationList({ activeId }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { data: conversations = [], isLoading } = useConversations();
  const [creating, setCreating] = useState(false);

  return (
    <>
      <Box sx={{ p: 1.5, display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        <Typography variant="h6">Tin nhắn</Typography>
        <Button size="small" onClick={() => setCreating(true)}>Tạo nhóm chat</Button>
      </Box>

      {!isLoading && conversations.length === 0 && (
        <Typography color="text.secondary" sx={{ p: 2 }}>Chưa có cuộc trò chuyện nào</Typography>
      )}

      <List disablePadding>
        {conversations.map((c) => {
          const last = c.lastMessage;
          const unread = c.unreadCount > 0;
          const prefix = !last ? '' : last.senderId === user.id ? 'Bạn: '
            : c.type === 'GROUP' ? `${last.senderName}: ` : '';
          return (
            <ListItemButton key={c.id} selected={c.id === activeId}
                            onClick={() => navigate(`/messages/${c.id}`)}>
              <ListItemAvatar>
                <Badge color="error" badgeContent={c.muted ? 0 : c.unreadCount}>
                  <ChatAvatar conversation={c} />
                </Badge>
              </ListItemAvatar>
              <ListItemText
                primary={c.name}
                secondary={last ? prefix + last.text : 'Chưa có tin nhắn'}
                slotProps={{
                  primary: { noWrap: true, sx: { fontWeight: unread ? 700 : 400 } },
                  // The preview line is bold and darker too, so the whole row stands out
                  secondary: { noWrap: true, sx: unread ? { fontWeight: 700, color: 'text.primary' } : undefined },
                }}
              />
            </ListItemButton>
          );
        })}
      </List>

      <NewGroupChatDialog open={creating} onClose={() => setCreating(false)} />
    </>
  );
}
