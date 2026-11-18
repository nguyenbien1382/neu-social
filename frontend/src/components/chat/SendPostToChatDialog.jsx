import { useState } from 'react';
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material';
import { chatApi } from '../../api/chatApi';
import { useConversations } from '../../hooks/useChat';
import ConversationPicker from './ConversationPicker';

export default function SendPostToChatDialog({ open, onClose, postId }) {
  const conversationQuery = useConversations();
  const { data: conversations = [], isLoading } = conversationQuery;
  const [sent, setSent] = useState([]);
  const [sending, setSending] = useState([]);          // conversations with a request in flight
  const [error, setError] = useState('');

  const send = async (conversationId) => {
    setError('');
    setSending((s) => [...s, conversationId]);
    try {
      await chatApi.send(conversationId, { type: 'POST', postId });
      setSent((s) => [...s, conversationId]);
    } catch (e) {
      setError(e.response?.data?.message ?? 'Không gửi được');
    } finally {
      setSending((s) => s.filter((id) => id !== conversationId));
    }
  };

  const close = () => {
    setSent([]);
    setError('');
    onClose();
  };

  return (
    <Dialog open={open} onClose={close} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Gửi qua tin nhắn</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5, pt: 1.5 }}>
        {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
        <ConversationPicker conversations={conversations} isLoading={isLoading}
                            query={conversationQuery} sent={sent} sending={sending} onSend={send} />
      </DialogContent>
      <DialogActions>
        <Button onClick={close}>{sent.length > 0 ? 'Xong' : 'Đóng'}</Button>
      </DialogActions>
    </Dialog>
  );
}
