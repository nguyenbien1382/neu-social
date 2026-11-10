import { useState } from 'react';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle,
  List, ListItem, ListItemAvatar, ListItemText, Typography,
} from '@mui/material';
import { useQueryClient } from '@tanstack/react-query';
import { chatApi } from '../../api/chatApi';
import { useConversations } from '../../hooks/useChat';
import { previewOf } from './messageText';
import ChatAvatar from './ChatAvatar';

/** Forwards one message to any of the user's conversations, one "Gửi" button per conversation. */
export default function ForwardMessageDialog({ message, onClose }) {
  if (!message) return null;
  // Keyed by message, so forwarding another message starts with a fresh list (no leftover "Đã gửi")
  return <ForwardBody key={message.id} message={message} onClose={onClose} />;
}

function ForwardBody({ message, onClose }) {
  const queryClient = useQueryClient();
  const { data: conversations = [] } = useConversations();
  const [sent, setSent] = useState([]);
  const [sending, setSending] = useState([]);          // conversations with a request in flight
  const [error, setError] = useState('');

  const forward = async (conversationId) => {
    setError('');
    setSending((s) => [...s, conversationId]);
    try {
      await chatApi.forward(message.id, [conversationId]);
      setSent((s) => [...s, conversationId]);
      // Refresh in the background; nothing waits on it, so the next "Gửi" works right away
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['messages', conversationId] });
    } catch (e) {
      setError(e.response?.data?.message ?? 'Không chuyển tiếp được');
    } finally {
      setSending((s) => s.filter((id) => id !== conversationId));
    }
  };

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Chuyển tiếp tin nhắn</DialogTitle>
      <DialogContent>
        <Typography variant="body2" color="text.secondary" noWrap sx={{ mb: 1 }}>
          {previewOf(message)}
        </Typography>
        {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
        <List dense>
          {conversations.map((c) => (
            <ListItem key={c.id}
                      secondaryAction={
                        <Button size="small" disabled={sent.includes(c.id) || sending.includes(c.id)}
                                onClick={() => forward(c.id)}>
                          {sent.includes(c.id) ? 'Đã gửi' : sending.includes(c.id) ? 'Đang gửi...' : 'Gửi'}
                        </Button>
                      }>
              <ListItemAvatar><ChatAvatar conversation={c} /></ListItemAvatar>
              <ListItemText primary={c.name}
                            secondary={c.type === 'GROUP' ? `Nhóm · ${c.memberCount} thành viên` : null} />
            </ListItem>
          ))}
        </List>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Đóng</Button>
      </DialogActions>
    </Dialog>
  );
}
