import { useState } from 'react';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle,
  List, ListItem, ListItemAvatar, ListItemText, Typography,
} from '@mui/material';
import { chatApi } from '../../api/chatApi';
import { useConversations } from '../../hooks/useChat';
import ChatAvatar from './ChatAvatar';

export default function SendPostToChatDialog({ open, onClose, postId }) {
  const { data: conversations = [] } = useConversations();
  const [sent, setSent] = useState([]);
  const [error, setError] = useState('');

  const send = async (conversationId) => {
    setError('');
    try {
      await chatApi.send(conversationId, { type: 'POST', postId });
      setSent((s) => [...s, conversationId]);
    } catch (e) {
      setError(e.response?.data?.message ?? 'Không gửi được');
    }
  };

  const close = () => {
    setSent([]);
    setError('');
    onClose();
  };

  return (
    <Dialog open={open} onClose={close} fullWidth maxWidth="xs">
      <DialogTitle>Gửi qua tin nhắn</DialogTitle>
      <DialogContent>
        {error && <Alert severity="error">{error}</Alert>}
        {conversations.length === 0 && (
          <Typography color="text.secondary" sx={{ py: 1 }}>
            Bạn chưa có cuộc trò chuyện nào. Hãy nhắn tin cho ai đó từ trang cá nhân của họ trước.
          </Typography>
        )}
        <List dense>
          {conversations.map((c) => (
            <ListItem key={c.id}
                      secondaryAction={
                        <Button size="small" disabled={sent.includes(c.id)} onClick={() => send(c.id)}>
                          {sent.includes(c.id) ? 'Đã gửi' : 'Gửi'}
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
        <Button onClick={close}>Đóng</Button>
      </DialogActions>
    </Dialog>
  );
}
