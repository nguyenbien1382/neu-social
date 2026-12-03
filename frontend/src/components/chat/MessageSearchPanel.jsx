import { useEffect, useRef, useState } from 'react';
import {
  Box, Button, ButtonBase, IconButton, InputAdornment, TextField, Typography,
} from '@mui/material';
import { Search, X } from 'lucide-react';
import { useMessageSearch } from '../../hooks/useChat';
import { useDebounce } from '../../hooks/useDebounce';
import { jumpToMessage } from '../../utils/chat';
import { LoadingState } from '../ui/States';

const MAX_PAGES_TO_LOAD = 15;          // how far back "go to message" will load before giving up

const when = (value) =>
  new Date(value).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: '2-digit' });

/**
 * Search box under the chat header. `messages` is the conversation's message query: to show a result
 * that is older than what's loaded, older pages are fetched until the message is on screen.
 */
export default function MessageSearchPanel({ conversationId, messages, onClose }) {
  const [text, setText] = useState('');
  const [note, setNote] = useState('');
  const q = useDebounce(text.trim(), 350);
  const results = useMessageSearch(conversationId, q);
  const items = results.data?.pages.flatMap((p) => p.items) ?? [];
  const jumpSeqRef = useRef(0);

  useEffect(() => () => { jumpSeqRef.current += 1; }, []);

  const open = async (id) => {
    const seq = ++jumpSeqRef.current;
    setNote('');
    if (jumpToMessage(id)) return;
    let hasMore = messages.hasNextPage;
    try {
      for (let i = 0; i < MAX_PAGES_TO_LOAD && hasMore; i += 1) {
        if (jumpSeqRef.current !== seq) return;
        const res = await messages.fetchNextPage();
        if (jumpSeqRef.current !== seq) return;
        if (res.isError) {
          setNote('Không thể tải thêm tin nhắn cũ hơn.');
          return;
        }
        await new Promise((r) => requestAnimationFrame(r));      // let the new page render first
        if (jumpSeqRef.current !== seq) return;
        if (jumpToMessage(id)) return;
        hasMore = res.hasNextPage;
      }
      if (jumpSeqRef.current === seq) {
        setNote('Tin nhắn này quá cũ để hiển thị trong khung chat.');
      }
    } catch {
      if (jumpSeqRef.current === seq) {
        setNote('Không thể tải thêm tin nhắn cũ hơn.');
      }
    }
  };

  return (
    <Box sx={{ borderBottom: 1, borderColor: 'divider', bgcolor: 'background.paper' }}>
      <Box sx={{ px: 1.5, py: 1, display: 'flex', gap: 1, alignItems: 'center' }}>
        <TextField autoFocus fullWidth size="small" placeholder="Tìm tin nhắn (ít nhất 2 ký tự)" value={text}
                   onChange={(e) => setText(e.target.value)}
                   onKeyDown={(e) => { if (e.key === 'Escape') onClose(); }}
                   slotProps={{
                     htmlInput: { 'aria-label': 'Tìm tin nhắn' },
                     input: { startAdornment: <InputAdornment position="start"><Search size={16} /></InputAdornment> },
                   }} />
        <IconButton size="small" aria-label="Đóng tìm kiếm" onClick={onClose}><X size={18} /></IconButton>
      </Box>
      {q.length >= 2 && (
        <Box sx={{ maxHeight: 260, overflowY: 'auto', pb: 1 }}>
          {results.isLoading && <LoadingState compact size={18} />}
          {!results.isLoading && items.length === 0 && (
            <Typography variant="body2" color="text.secondary" sx={{ px: 2, py: 1 }}>Không tìm thấy tin nhắn nào.</Typography>
          )}
          {note && <Typography variant="caption" color="warning.main" sx={{ px: 2, display: 'block' }}>{note}</Typography>}
          {items.map((m) => (
            <ButtonBase key={m.id} onClick={() => open(m.id)}
                        sx={{ display: 'block', width: '100%', textAlign: 'left', px: 2, py: 0.75,
                              '&:hover': { bgcolor: 'action.hover' } }}>
              <Typography variant="caption" color="text.secondary">
                {m.mine ? 'Bạn' : m.sender.fullName} · {when(m.createdAt)}
              </Typography>
              <Typography variant="body2" noWrap>{m.content}</Typography>
            </ButtonBase>
          ))}
          {results.hasNextPage && (
            <Box sx={{ textAlign: 'center' }}>
              <Button size="small" onClick={() => results.fetchNextPage()} disabled={results.isFetchingNextPage}>
                Xem thêm kết quả
              </Button>
            </Box>
          )}
        </Box>
      )}
    </Box>
  );
}
