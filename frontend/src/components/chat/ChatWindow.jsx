import { useEffect, useRef, useState } from 'react';
import {
  Alert, Box, Button, ButtonBase, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, Divider,
  IconButton, Menu, MenuItem, Popover, Stack, TextField, Tooltip, Typography, useMediaQuery,
} from '@mui/material';
import {
  ArrowLeft, BellOff, EllipsisVertical, Paperclip, Pencil, Pin, Search, SearchX, SendHorizontal, X,
} from 'lucide-react';
import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { fileApi } from '../../api/fileApi';
import {
  useChatAction, useConversation, useMarkRead, useMessageAction, useMessageRequest, useMessages, usePinnedMessages,
  useReads, useSendMessage, useTypingNotifier,
} from '../../hooks/useChat';
import { useTypingNames } from '../../realtime/RealtimeProvider';
import MessageBubble from './MessageBubble';
import ForwardMessageDialog from './ForwardMessageDialog';
import ChatAvatar from './ChatAvatar';
import { previewOf } from './messageText';
import ChatMembersDialog from './ChatMembersDialog';
import MessageSearchPanel from './MessageSearchPanel';
import ConfirmDialog from '../ui/ConfirmDialog';
import PageTitle from '../ui/PageTitle';
import { EmptyState } from '../ui/States';

const messageOf = (e, fallback) => e.response?.data?.message ?? fallback;

/**
 * What to show under my newest message: who has read it. A message counts as seen by someone when
 * its createdAt is at or before their lastReadAt.
 */
function seenState(message, reads, isGroup) {
  if (!message) return null;
  const readers = reads.filter((r) => r.lastReadAt && new Date(r.lastReadAt) >= new Date(message.createdAt));
  if (readers.length === 0) return 'sent';
  return isGroup ? readers.map((r) => r.user) : 'seen';
}

export default function ChatWindow({ conversationId }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { data: conversation, isError, error: conversationError } = useConversation(conversationId);
  const messages = useMessages(conversationId);
  const send = useSendMessage(conversationId);
  const markRead = useMarkRead();
  const action = useChatAction(conversationId);
  const { data: pins = [] } = usePinnedMessages(conversationId);
  const { data: reads = [] } = useReads(conversationId);
  const messageAction = useMessageAction(conversationId);
  const request = useMessageRequest(conversationId);
  const notifyTyping = useTypingNotifier(conversationId);
  const typingNames = useTypingNames(conversationId);
  // Phones and tablets have no hover, so the bubbles show their buttons differently there.
  // Read once here rather than once per message bubble.
  const touch = useMediaQuery('(hover: none)');

  const [text, setText] = useState('');
  const [error, setError] = useState('');
  const [uploading, setUploading] = useState(false);
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [membersOpen, setMembersOpen] = useState(false);
  const [renameOpen, setRenameOpen] = useState(false);
  const [renameValue, setRenameValue] = useState('');
  const [renameError, setRenameError] = useState('');
  const [replyingTo, setReplyingTo] = useState(null);       // the message being answered
  const [editing, setEditing] = useState(null);             // my message being edited
  const [forwarding, setForwarding] = useState(null);       // the message being forwarded
  const [pinsAnchor, setPinsAnchor] = useState(null);
  const [confirmLeave, setConfirmLeave] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [searching, setSearching] = useState(false);
  const fileInput = useRef(null);
  const textInput = useRef(null);
  const wasLoaded = useRef(false);

  const items = messages.data?.pages.flatMap((p) => p.items) ?? [];   // newest first
  const newestId = items[0]?.id;
  const myNewest = items.find((m) => m.mine && !m.recalled && !m.hiddenByAdmin);

  // Track whether this conversation had loaded; if it disappears (disbanded / removed) via realtime, auto-exit
  const loaded = Boolean(conversation);
  useEffect(() => {
    if (loaded) wasLoaded.current = true;
  }, [loaded]);

  useEffect(() => {
    if (wasLoaded.current && isError && conversationError?.response?.status === 404) {
      const numId = Number(conversationId);
      if (Number.isInteger(numId) && numId > 0) {
        queryClient.removeQueries({ queryKey: ['conversations', 'detail', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'members', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'pins', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'reads', numId] });
        queryClient.removeQueries({ queryKey: ['messages', numId] });
        queryClient.removeQueries({ queryKey: ['messageSearch', numId] });
      }
      navigate('/messages', { replace: true });
    }
  }, [conversationId, conversationError, isError, navigate, queryClient]);

  // Opening the conversation, or receiving a message while it is open, marks it as read
  useEffect(() => {
    if (loaded && newestId) markRead.mutate(conversationId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [conversationId, loaded, newestId]);

  if (isError) {
    return (
      <Box sx={{ m: 'auto' }}>
        <EmptyState icon={SearchX} title="Không tìm thấy cuộc trò chuyện"
                    description="Cuộc trò chuyện này không tồn tại hoặc bạn không còn là thành viên."
                    action={<Button variant="outlined" onClick={() => navigate('/messages')}>Về danh sách tin nhắn</Button>} />
      </Box>
    );
  }
  if (!conversation) return null;

  const isGroup = conversation.type === 'GROUP';
  const isAdmin = conversation.myRole === 'ADMIN';
  // Message request from someone who isn't a friend. The server says which side we are on:
  // requestPending = I received it (accept / decline), requestedByMe = I sent it (waiting).
  const showRequestBanner = Boolean(conversation.requestPending);
  const waitingForThem = Boolean(conversation.requestedByMe);

  const submit = (body) => {
    setError('');
    const wasPending = showRequestBanner;
    send.mutate({ ...body, replyToId: replyingTo?.id ?? null }, {
      onSuccess: () => {
        if (body.type === 'TEXT') setText('');
        setReplyingTo(null);
        if (wasPending) navigate(`/messages/${conversationId}`, { replace: true });
      },
      onError: (e) => setError(messageOf(e, 'Không gửi được tin nhắn')),
    });
  };

  const startEdit = (message) => {
    setReplyingTo(null);
    setEditing(message);
    setText(message.content ?? '');
    requestAnimationFrame(() => textInput.current?.focus());
  };
  const cancelEdit = () => {
    setEditing(null);
    setText('');
  };

  const sendText = () => {
    if (!text.trim() || send.isPending || messageAction.isPending) return;
    if (editing) {
      if (text.trim() === (editing.content ?? '').trim()) { cancelEdit(); return; }
      messageAction.mutate({ action: 'edit', messageId: editing.id, content: text.trim() }, {
        onSuccess: cancelEdit,
        onError: (e) => setError(messageOf(e, 'Không sửa được tin nhắn')),
      });
      return;
    }
    submit({ type: 'TEXT', content: text });
  };

  const onFile = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || uploading) return;
    setError('');
    setUploading(true);
    try {
      const uploaded = await fileApi.upload(file);          // upload first, then send (as in Phase 4)
      submit({ type: 'FILE', fileId: uploaded.id });
    } catch (err) {
      setError(messageOf(err, 'Không tải được tệp lên'));
    } finally {
      setUploading(false);
    }
  };

  const openRename = () => {
    setMenuAnchor(null);
    setRenameValue(conversation.name ?? '');
    setRenameError('');
    setRenameOpen(true);
  };
  const submitRename = (e) => {
    e.preventDefault();
    const trimmed = renameValue.trim();
    if (!trimmed || action.isPending) return;
    if (trimmed === (conversation.name ?? '').trim()) {
      setRenameOpen(false);
      return;
    }
    setRenameError('');
    action.mutate({ action: 'rename', name: trimmed }, {
      onSuccess: () => setRenameOpen(false),
      onError: (err) => setRenameError(messageOf(err, 'Không đổi được tên nhóm chat')),
    });
  };

  const askLeave = () => {
    setMenuAnchor(null);
    setConfirmLeave(true);
  };
  const leave = () =>
    action.mutate({ action: 'leave' }, {
      onSuccess: () => navigate('/messages'),
      onError: (e) => { setConfirmLeave(false); setError(messageOf(e, 'Không rời được nhóm chat')); },
    });

  const askDelete = () => {
    setMenuAnchor(null);
    setConfirmDelete(true);
  };
  const deleteGroup = () =>
    action.mutate({ action: 'deleteGroup' }, {
      onSuccess: () => navigate('/messages', { replace: true }),
      onError: (e) => { setConfirmDelete(false); setError(messageOf(e, 'Không giải tán được nhóm chat')); },
    });

  const answerRequest = (accept) =>
    request.mutate(accept, {
      onSuccess: () => {
        if (accept) navigate(`/messages/${conversationId}`, { replace: true });
        else navigate('/messages?box=requests');
      },
      onError: (e) => setError(messageOf(e, 'Không xử lý được tin nhắn chờ')),
    });

  return (
    <>
      <PageTitle>{conversation.name}</PageTitle>
      {/* Header */}
      <Box sx={{ px: { xs: 1, sm: 2 }, py: 1.25, display: 'flex', alignItems: 'center', gap: 1.25,
                 borderBottom: 1, borderColor: 'divider' }}>
        <IconButton aria-label="Quay lại danh sách" onClick={() => navigate('/messages')}
                    sx={{ display: { md: 'none' } }}>
          <ArrowLeft size={20} />
        </IconButton>
        <ChatAvatar conversation={conversation} />
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.75, minWidth: 0 }}>
            <Typography variant="subtitle1" noWrap>{conversation.name}</Typography>
            {conversation.muted && (
              <Tooltip title="Đã tắt thông báo">
                <Box component="span" aria-label="Đã tắt thông báo"
                     sx={{ display: 'inline-flex', color: 'text.secondary', flexShrink: 0 }}>
                  <BellOff size={15} aria-hidden="true" />
                </Box>
              </Tooltip>
            )}
          </Box>
          {isGroup && (
            <Typography variant="caption" color="text.secondary">
              {conversation.memberCount} thành viên
            </Typography>
          )}
        </Box>
        <Tooltip title="Tìm trong cuộc trò chuyện">
          <IconButton aria-label="Tìm trong cuộc trò chuyện" aria-pressed={searching}
                      onClick={() => setSearching((v) => !v)}
                      sx={{ color: searching ? 'primary.dark' : undefined }}>
            <Search size={19} />
          </IconButton>
        </Tooltip>
        <IconButton aria-label="Tùy chọn cuộc trò chuyện" onClick={(e) => setMenuAnchor(e.currentTarget)}>
          <EllipsisVertical size={20} />
        </IconButton>
        <Menu anchorEl={menuAnchor} open={!!menuAnchor} onClose={() => setMenuAnchor(null)}>
          {!isGroup && conversation.otherUser && (
            <MenuItem onClick={() => { setMenuAnchor(null); navigate(`/users/${conversation.otherUser.id}`); }}>Xem trang cá nhân</MenuItem>
          )}
          <MenuItem onClick={() => { setMenuAnchor(null); action.mutate({ action: 'mute', muted: !conversation.muted }); }}>
            {conversation.muted ? 'Bật thông báo' : 'Tắt thông báo'}
          </MenuItem>
          {isGroup && <MenuItem onClick={() => { setMenuAnchor(null); setMembersOpen(true); }}>Thành viên</MenuItem>}
          {isGroup && isAdmin && <MenuItem onClick={openRename}>Đổi tên nhóm chat</MenuItem>}
          {isGroup && <MenuItem onClick={askLeave} sx={{ color: 'error.main' }}>Rời nhóm chat</MenuItem>}
          {isGroup && isAdmin && <MenuItem onClick={askDelete} sx={{ color: 'error.main' }}>Giải tán nhóm chat</MenuItem>}
        </Menu>
      </Box>

      {searching && (
        <MessageSearchPanel conversationId={conversationId} messages={messages} onClose={() => setSearching(false)} />
      )}

      {/* A chat started by someone who isn't a friend waits here until accepted */}
      {showRequestBanner && (
        <Alert severity="info" icon={false} sx={{ borderRadius: 0, alignItems: 'center' }}
               action={(
                 <Stack direction="row" spacing={1}>
                   <Button size="small" variant="contained" disabled={request.isPending} onClick={() => answerRequest(true)}>
                     Chấp nhận
                   </Button>
                   <Button size="small" color="inherit" disabled={request.isPending} onClick={() => answerRequest(false)}>
                     Từ chối
                   </Button>
                 </Stack>
               )}>
          <b>{conversation.name}</b> chưa là bạn bè của bạn. Chấp nhận để chuyển cuộc trò chuyện vào hộp thư;
          từ chối sẽ xóa cuộc trò chuyện. Trả lời tin nhắn cũng là chấp nhận.
        </Alert>
      )}
      {waitingForThem && (
        <Alert severity="info" sx={{ borderRadius: 0 }}>
          Đang chờ {conversation.name} chấp nhận. Tin nhắn của bạn nằm trong mục “Tin nhắn chờ” của họ vì hai bạn chưa là bạn bè.
        </Alert>
      )}

      {/* Pinned messages: the latest one, click to see them all */}
      {pins.length > 0 && (
        <ButtonBase component="button" type="button" aria-haspopup="dialog" aria-expanded={Boolean(pinsAnchor)}
                    onClick={(e) => setPinsAnchor(e.currentTarget)}
                    sx={{ width: '100%', textAlign: 'left', px: 2, py: 0.75, display: 'flex', alignItems: 'center', gap: 1,
                          borderBottom: 1, borderColor: 'divider', '&:hover': { bgcolor: 'action.hover' } }}>
          <Box component="span" sx={{ display: 'inline-flex', color: 'primary.dark' }}><Pin size={16} /></Box>
          <Typography variant="body2" noWrap sx={{ flex: 1, minWidth: 0 }}>
            <b>{pins[0].sender.fullName}:</b> {previewOf(pins[0])}
          </Typography>
          {pins.length > 1 && (
            <Typography variant="caption" color="text.secondary">+{pins.length - 1} tin đã ghim</Typography>
          )}
        </ButtonBase>
      )}
      <Popover anchorEl={pinsAnchor} open={Boolean(pinsAnchor) && pins.length > 0} onClose={() => setPinsAnchor(null)}
               anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
               slotProps={{ paper: { sx: { width: 360, maxWidth: 'calc(100vw - 32px)', maxHeight: 400, overflowY: 'auto' } } }}>
        <Stack divider={<Divider />}>
          {pins.map((p) => (
            <Stack key={p.id} direction="row" spacing={1} sx={{ px: 2, py: 1.25, alignItems: 'center' }}>
              <Typography variant="body2" sx={{ flex: 1, minWidth: 0, overflowWrap: 'anywhere' }}>
                <b>{p.sender.fullName}:</b> {previewOf(p)}
              </Typography>
              <Button size="small" disabled={messageAction.isPending}
                      onClick={() => {
                        if (pins.length <= 1) setPinsAnchor(null);
                        messageAction.mutate({ action: 'unpin', messageId: p.id }, {
                          onError: (e) => setError(messageOf(e, 'Không thể bỏ ghim tin nhắn')),
                        });
                      }}>
                Bỏ ghim
              </Button>
            </Stack>
          ))}
        </Stack>
      </Popover>

      {/* Messages: column-reverse keeps the view pinned to the newest message */}
      <Box sx={{ flex: 1, overflowY: 'auto', p: 2, display: 'flex', flexDirection: 'column-reverse',
                 bgcolor: 'surface.muted' }}>
        {typingNames.length > 0 && (
          <Typography variant="caption" color="text.secondary" aria-live="polite"
                      sx={{ fontStyle: 'italic', pl: 5, pt: 0.5 }}>
            {typingNames.length === 1 ? `${typingNames[0]} đang nhập...`
              : typingNames.length === 2 ? `${typingNames[0]} và ${typingNames[1]} đang nhập...`
                : `${typingNames[0]} và ${typingNames.length - 1} người khác đang nhập...`}
          </Typography>
        )}
        {items.map((m, i) => (
          <MessageBubble key={m.id} message={m} conversationId={conversationId}
                         showSender={isGroup && items[i + 1]?.sender.id !== m.sender.id}
                         seen={m.id === myNewest?.id ? seenState(m, reads, isGroup) : null}
                         onReply={(msg) => { if (editing) cancelEdit(); setReplyingTo(msg); }}
                         onForward={setForwarding} onEdit={startEdit} touch={touch} />
        ))}
        {messages.hasNextPage && (
          <Button size="small" onClick={() => messages.fetchNextPage()} disabled={messages.isFetchingNextPage}>
            Xem tin nhắn cũ hơn
          </Button>
        )}
        {!messages.isLoading && items.length === 0 && (
          <Typography variant="body2" color="text.secondary" align="center" sx={{ py: 3 }}>
            Chưa có tin nhắn nào. Hãy gửi lời chào đầu tiên!
          </Typography>
        )}
      </Box>

      {/* Composer */}
      {error && <Alert severity="error" onClose={() => setError('')}>{error}</Alert>}
      {(replyingTo || editing) && (
        <Box sx={{ px: 2, pt: 1, display: 'flex', alignItems: 'center', gap: 1, borderTop: 1, borderColor: 'divider' }}>
          <Box sx={{ flex: 1, minWidth: 0, borderLeft: 3, borderColor: 'primary.main', pl: 1 }}>
            <Typography variant="caption" color="text.secondary" sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
              {editing ? <><Pencil size={13} /> Đang chỉnh sửa tin nhắn</>
                : `Đang trả lời ${replyingTo.mine ? 'chính bạn' : replyingTo.sender.fullName}`}
            </Typography>
            <Typography variant="body2" noWrap>{previewOf(editing ?? replyingTo)}</Typography>
          </Box>
          <IconButton size="small" aria-label={editing ? 'Hủy chỉnh sửa' : 'Hủy trả lời'}
                      onClick={() => (editing ? cancelEdit() : setReplyingTo(null))}>
            <X size={16} />
          </IconButton>
        </Box>
      )}
      <Box component="form" onSubmit={(e) => { e.preventDefault(); sendText(); }}
           sx={{ p: 1.5, display: 'flex', alignItems: 'center', gap: 1, borderTop: 1, borderColor: 'divider' }}>
        <input ref={fileInput} type="file" hidden onChange={onFile} />
        <IconButton type="button" aria-label="Đính kèm tệp" disabled={Boolean(editing) || uploading}
                    onClick={() => fileInput.current?.click()}>
          {uploading ? <CircularProgress size={18} /> : <Paperclip size={20} />}
        </IconButton>
        <TextField
          fullWidth multiline maxRows={4} size="small" inputRef={textInput}
          placeholder={editing ? 'Sửa tin nhắn...' : 'Nhập tin nhắn...'}
          slotProps={{ htmlInput: { maxLength: 5000, 'aria-label': editing ? 'Sửa tin nhắn' : 'Nhập tin nhắn', enterKeyHint: 'send' } }}
          sx={{ '& .MuiOutlinedInput-root': { borderRadius: 5 } }}
          value={text}
          onChange={(e) => {
            setText(e.target.value);
            if (e.target.value.trim() && !editing) notifyTyping();
          }}
          onKeyDown={(e) => {
            // isComposing + keyCode 229 (Safari WebKit bug 165004): don't send while IME is composing
            if (e.key === 'Enter' && !e.shiftKey) {
              e.preventDefault();
              if (e.nativeEvent.isComposing || e.keyCode === 229) return;
              sendText();
            }
            if (e.key === 'Escape' && editing) cancelEdit();
          }}
        />
        <IconButton type="submit" aria-label={editing ? 'Lưu' : 'Gửi'}
                    disabled={!text.trim() || send.isPending || messageAction.isPending}
                    sx={{ bgcolor: 'primary.dark', color: 'common.white', '&:hover': { bgcolor: 'brand.tealDeep' },
                          '&.Mui-disabled': { bgcolor: 'action.disabledBackground' } }}>
          {editing ? <Pencil size={18} /> : <SendHorizontal size={19} />}
        </IconButton>
      </Box>

      <ForwardMessageDialog message={forwarding} onClose={() => setForwarding(null)} />

      <ConfirmDialog open={confirmLeave} danger busy={action.isPending}
                     title="Rời nhóm chat?"
                     text="Bạn sẽ không nhận được tin nhắn mới của nhóm này nữa."
                     confirmLabel="Rời nhóm"
                     onConfirm={leave} onClose={() => setConfirmLeave(false)} />

      <ConfirmDialog open={confirmDelete} danger busy={action.isPending}
                     title="Giải tán nhóm chat?"
                     text="Toàn bộ tin nhắn và tệp đính kèm trong nhóm chat này sẽ bị xóa vĩnh viễn với tất cả thành viên và không thể hoàn tác."
                     confirmLabel="Giải tán nhóm"
                     onConfirm={deleteGroup} onClose={() => setConfirmDelete(false)} />

      <Dialog open={renameOpen} onClose={() => !action.isPending && setRenameOpen(false)} fullWidth maxWidth="xs">
        <Box component="form" onSubmit={submitRename}>
          <DialogTitle>Đổi tên nhóm chat</DialogTitle>
          <DialogContent>
            {renameError && <Alert severity="error" sx={{ mb: 1.5 }}>{renameError}</Alert>}
            <TextField
              autoFocus fullWidth margin="dense" label="Tên nhóm chat"
              value={renameValue}
              onChange={(e) => setRenameValue(e.target.value)}
              disabled={action.isPending}
              slotProps={{ htmlInput: { maxLength: 150 } }}
              helperText={`${renameValue.trim().length}/150 ký tự`}
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setRenameOpen(false)} disabled={action.isPending}>Hủy</Button>
            <Button type="submit" variant="contained"
                    disabled={!renameValue.trim() || renameValue.trim() === (conversation.name ?? '').trim() || action.isPending}>
              {action.isPending ? 'Đang lưu...' : 'Lưu'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>

      {isGroup && (
        <ChatMembersDialog open={membersOpen} onClose={() => setMembersOpen(false)} conversation={conversation} />
      )}
    </>
  );
}
