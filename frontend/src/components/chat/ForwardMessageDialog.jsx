import { useState } from 'react';
import {
  Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, Typography,
} from '@mui/material';
import { useQueryClient } from '@tanstack/react-query';
import { chatApi } from '../../api/chatApi';
import { useConversations } from '../../hooks/useChat';
import { previewOf } from './messageText';
import ConversationPicker from './ConversationPicker';

/** Forwards one message to any of the user's conversations, one "Gửi" button per conversation. */
export default function ForwardMessageDialog({ message, onClose }) {
  if (!message) return null;
  // Keyed by message, so forwarding another message starts with a fresh list (no leftover "Đã gửi")
  return <ForwardBody key={message.id} message={message} onClose={onClose} />;
}

function ForwardBody({ message, onClose }) {
  const queryClient = useQueryClient();
  const conversationQuery = useConversations();
  const { data: conversations = [], isLoading } = conversationQuery;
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
    <Dialog open onClose={onClose} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Chuyển tiếp tin nhắn</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5, pt: 1.5 }}>
        {/* The message being forwarded, shown as a quote */}
        <Box sx={{ mx: 1, mb: 1.5, pl: 1.5, py: 0.75, borderLeft: 3, borderColor: 'primary.main',
                   bgcolor: 'surface.muted', borderRadius: '0 8px 8px 0' }}>
          <Typography variant="caption" color="text.secondary" component="div">
            {message.mine ? 'Tin nhắn của bạn' : message.sender?.fullName}
          </Typography>
          <Typography variant="body2" noWrap>{previewOf(message)}</Typography>
        </Box>
        {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
        <ConversationPicker conversations={conversations} isLoading={isLoading}
                            query={conversationQuery} sent={sent} sending={sending} onSend={forward} />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>{sent.length > 0 ? 'Xong' : 'Đóng'}</Button>
      </DialogActions>
    </Dialog>
  );
}
