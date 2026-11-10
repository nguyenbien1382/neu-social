import { useEffect, useRef, useState } from 'react';
import {
  Alert, Box, Button, IconButton, Menu, MenuItem, TextField, Typography,
} from '@mui/material';
import AttachFileIcon from '@mui/icons-material/AttachFile';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import SendIcon from '@mui/icons-material/Send';
import CloseIcon from '@mui/icons-material/Close';
import PushPinIcon from '@mui/icons-material/PushPin';
import { useNavigate } from 'react-router-dom';
import { fileApi } from '../../api/fileApi';
import {
  useChatAction, useConversation, useMarkRead, useMessageAction, useMessages, usePinnedMessages, useSendMessage,
} from '../../hooks/useChat';
import MessageBubble from './MessageBubble';
import ForwardMessageDialog from './ForwardMessageDialog';
import ChatAvatar from './ChatAvatar';
import { previewOf } from './messageText';
import ChatMembersDialog from './ChatMembersDialog';

const messageOf = (e, fallback) => e.response?.data?.message ?? fallback;

export default function ChatWindow({ conversationId }) {
  const navigate = useNavigate();
  const { data: conversation, isError } = useConversation(conversationId);
  const messages = useMessages(conversationId);
  const send = useSendMessage(conversationId);
  const markRead = useMarkRead();
  const action = useChatAction(conversationId);
  const { data: pins = [] } = usePinnedMessages(conversationId);
  const messageAction = useMessageAction(conversationId);

  const [text, setText] = useState('');
  const [error, setError] = useState('');
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [membersOpen, setMembersOpen] = useState(false);
  const [replyingTo, setReplyingTo] = useState(null);       // the message being answered
  const [forwarding, setForwarding] = useState(null);       // the message being forwarded
  const [pinsAnchor, setPinsAnchor] = useState(null);
  const fileInput = useRef(null);

  const items = messages.data?.pages.flatMap((p) => p.items) ?? [];   // newest first
  const newestId = items[0]?.id;

  // Opening the conversation, or receiving a message while it is open, marks it as read
  useEffect(() => {
    if (newestId) markRead.mutate(conversationId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [conversationId, newestId]);

  if (isError) {
    return <Typography color="text.secondary" sx={{ m: 'auto' }}>Không tìm thấy cuộc trò chuyện</Typography>;
  }
  if (!conversation) return null;

  const isGroup = conversation.type === 'GROUP';

  const submit = (body) => {
    setError('');
    send.mutate({ ...body, replyToId: replyingTo?.id ?? null }, {
      onSuccess: () => {
        if (body.type === 'TEXT') setText('');
        setReplyingTo(null);
      },
      onError: (e) => setError(messageOf(e, 'Không gửi được tin nhắn')),
    });
  };

  const sendText = () => {
    if (text.trim() && !send.isPending) submit({ type: 'TEXT', content: text });
  };

  const onFile = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      const uploaded = await fileApi.upload(file);          // upload first, then send (as in Phase 4)
      submit({ type: 'FILE', fileId: uploaded.id });
    } catch (err) {
      setError(messageOf(err, 'Không tải được tệp lên'));
    }
  };

  const leave = () => {
    setMenuAnchor(null);
    if (window.confirm('Bạn có chắc muốn rời nhóm chat này?')) {
      action.mutate({ action: 'leave' }, { onSuccess: () => navigate('/messages') });
    }
  };

  return (
    <>
      {/* Header */}
      <Box sx={{ p: 1.5, display: 'flex', alignItems: 'center', gap: 1.5, borderBottom: 1, borderColor: 'divider' }}>
        <ChatAvatar conversation={conversation} />
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Typography variant="subtitle1" noWrap>{conversation.name}</Typography>
          {isGroup && (
            <Typography variant="caption" color="text.secondary">
              {conversation.memberCount} thành viên
            </Typography>
          )}
        </Box>
        <IconButton onClick={(e) => setMenuAnchor(e.currentTarget)}><MoreVertIcon /></IconButton>
        <Menu anchorEl={menuAnchor} open={!!menuAnchor} onClose={() => setMenuAnchor(null)}>
          {!isGroup && conversation.otherUser && (
            <MenuItem onClick={() => navigate(`/users/${conversation.otherUser.id}`)}>Xem trang cá nhân</MenuItem>
          )}
          <MenuItem onClick={() => { setMenuAnchor(null); action.mutate({ action: 'mute', muted: !conversation.muted }); }}>
            {conversation.muted ? 'Bật thông báo' : 'Tắt thông báo'}
          </MenuItem>
          {isGroup && <MenuItem onClick={() => { setMenuAnchor(null); setMembersOpen(true); }}>Thành viên</MenuItem>}
          {isGroup && <MenuItem onClick={leave}>Rời nhóm chat</MenuItem>}
        </Menu>
      </Box>

      {/* Pinned messages: the latest one, click to see them all */}
      {pins.length > 0 && (
        <Box onClick={(e) => setPinsAnchor(e.currentTarget)}
             sx={{ px: 2, py: 0.75, display: 'flex', alignItems: 'center', gap: 1, cursor: 'pointer',
                   borderBottom: 1, borderColor: 'divider', '&:hover': { bgcolor: 'action.hover' } }}>
          <PushPinIcon fontSize="small" color="primary" />
          <Typography variant="body2" noWrap sx={{ flex: 1, minWidth: 0 }}>
            <b>{pins[0].sender.fullName}:</b> {previewOf(pins[0])}
          </Typography>
          {pins.length > 1 && (
            <Typography variant="caption" color="text.secondary">+{pins.length - 1} tin đã ghim</Typography>
          )}
        </Box>
      )}
      <Menu anchorEl={pinsAnchor} open={Boolean(pinsAnchor)} onClose={() => setPinsAnchor(null)}
            slotProps={{ paper: { sx: { width: 360, maxHeight: 400 } } }}>
        {pins.map((p) => (
          <MenuItem key={p.id} disableRipple sx={{ gap: 1, whiteSpace: 'normal', cursor: 'default' }}>
            <Typography variant="body2" sx={{ flex: 1, minWidth: 0 }}>
              <b>{p.sender.fullName}:</b> {previewOf(p)}
            </Typography>
            <Button size="small" onClick={() => messageAction.mutate({ action: 'unpin', messageId: p.id })}>
              Bỏ ghim
            </Button>
          </MenuItem>
        ))}
      </Menu>

      {/* Messages: column-reverse keeps the view pinned to the newest message */}
      <Box sx={{ flex: 1, overflowY: 'auto', p: 2, display: 'flex', flexDirection: 'column-reverse' }}>
        {items.map((m, i) => (
          <MessageBubble key={m.id} message={m} conversationId={conversationId}
                         showSender={isGroup && items[i + 1]?.sender.id !== m.sender.id}
                         onReply={setReplyingTo} onForward={setForwarding} />
        ))}
        {messages.hasNextPage && (
          <Button size="small" onClick={() => messages.fetchNextPage()} disabled={messages.isFetchingNextPage}>
            Xem tin nhắn cũ hơn
          </Button>
        )}
        {!messages.isLoading && items.length === 0 && (
          <Typography color="text.secondary" align="center">Hãy gửi tin nhắn đầu tiên</Typography>
        )}
      </Box>

      {/* Composer */}
      {error && <Alert severity="error" onClose={() => setError('')}>{error}</Alert>}
      {replyingTo && (
        <Box sx={{ px: 2, pt: 1, display: 'flex', alignItems: 'center', gap: 1, borderTop: 1, borderColor: 'divider' }}>
          <Box sx={{ flex: 1, minWidth: 0, borderLeft: 3, borderColor: 'primary.main', pl: 1 }}>
            <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
              Đang trả lời {replyingTo.mine ? 'chính bạn' : replyingTo.sender.fullName}
            </Typography>
            <Typography variant="body2" noWrap>{previewOf(replyingTo)}</Typography>
          </Box>
          <IconButton size="small" aria-label="Hủy trả lời" onClick={() => setReplyingTo(null)}>
            <CloseIcon fontSize="small" />
          </IconButton>
        </Box>
      )}
      <Box sx={{ p: 1.5, display: 'flex', alignItems: 'flex-end', gap: 1, borderTop: 1, borderColor: 'divider' }}>
        <input ref={fileInput} type="file" hidden onChange={onFile} />
        <IconButton onClick={() => fileInput.current?.click()}><AttachFileIcon /></IconButton>
        <TextField
          fullWidth multiline maxRows={4} size="small" placeholder="Nhập tin nhắn..."
          value={text}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => {
            // isComposing: don't send while a Vietnamese input method is still composing a letter
            if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
              e.preventDefault();
              sendText();
            }
          }}
        />
        <IconButton color="primary" onClick={sendText} disabled={!text.trim() || send.isPending}>
          <SendIcon />
        </IconButton>
      </Box>

      <ForwardMessageDialog message={forwarding} onClose={() => setForwarding(null)} />

      {isGroup && (
        <ChatMembersDialog open={membersOpen} onClose={() => setMembersOpen(false)} conversation={conversation} />
      )}
    </>
  );
}
