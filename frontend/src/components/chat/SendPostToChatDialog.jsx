import { useEffect, useRef, useState } from 'react';
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material';
import { useQueryClient } from '@tanstack/react-query';
import { chatApi } from '../../api/chatApi';
import { useConversations } from '../../hooks/useChat';
import ConversationPicker from './ConversationPicker';

export default function SendPostToChatDialog({ open, onClose, postId }) {
  if (!open) return null;
  return <SendPostBody key={postId} onClose={onClose} postId={postId} />;
}

function SendPostBody({ onClose, postId }) {
  const queryClient = useQueryClient();
  const conversationQuery = useConversations(false, true);
  const { data: conversations = [], isLoading } = conversationQuery;
  const [sent, setSent] = useState([]);
  const [sending, setSending] = useState([]);          // conversations with a request in flight
  const [error, setError] = useState('');
  const mountedRef = useRef(true);

  useEffect(() => {
    mountedRef.current = true;
    return () => { mountedRef.current = false; };
  }, []);

  const send = async (conversationId) => {
    setError('');
    setSending((s) => [...s, conversationId]);
    try {
      await chatApi.send(conversationId, { type: 'POST', postId });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['messages', conversationId] });
      if (mountedRef.current) setSent((s) => [...s, conversationId]);
    } catch (e) {
      if (mountedRef.current) setError(e.response?.data?.message ?? 'Không gửi được');
    } finally {
      if (mountedRef.current) setSending((s) => s.filter((id) => id !== conversationId));
    }
  };

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Gửi qua tin nhắn</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5, pt: 1.5 }}>
        {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
        <ConversationPicker conversations={conversations} isLoading={isLoading}
                            query={conversationQuery} sent={sent} sending={sending} onSend={send} />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>{sent.length > 0 ? 'Xong' : 'Đóng'}</Button>
      </DialogActions>
    </Dialog>
  );
}
