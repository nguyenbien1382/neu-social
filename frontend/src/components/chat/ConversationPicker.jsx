import { Box, Button } from '@mui/material';
import { Check, MessagesSquare } from 'lucide-react';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import PickRow from '../ui/PickRow';
import ChatAvatar from './ChatAvatar';

/**
 * The list of the user's conversations with one "Gửi" button each, shared by "forward a message" and
 * "send a post to a chat". sent / sending = ids already sent to, and ids with a request in flight.
 * query = the useConversations() result, for the "Xem thêm" button.
 */
export default function ConversationPicker({ conversations, isLoading, sent, sending = [], onSend, query }) {
  if (isLoading) return <LoadingState compact />;
  if (query?.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  if (conversations.length === 0) {
    return (
      <EmptyState compact icon={MessagesSquare} title="Bạn chưa có cuộc trò chuyện nào"
                  description="Hãy nhắn tin cho ai đó từ trang cá nhân của họ trước." />
    );
  }

  const rows = conversations.map((c) => {
    const done = sent.includes(c.id);
    const busy = sending.includes(c.id);
    return (
      <PickRow key={c.id} avatar={<ChatAvatar conversation={c} size={38} />} primary={c.name}
               secondary={c.type === 'GROUP' ? `Nhóm · ${c.memberCount} thành viên` : null}
               action={(
                 <Button size="small" variant={done ? 'text' : 'outlined'} disabled={done || busy}
                         startIcon={done ? <Check size={15} /> : null} onClick={() => onSend(c.id)}
                         sx={{ minWidth: 76 }}>
                   {done ? 'Đã gửi' : busy ? 'Đang gửi...' : 'Gửi'}
                 </Button>
               )} />
    );
  });

  return (
    <>
      {rows}
      {query?.hasNextPage && (
        <Box sx={{ textAlign: 'center', pt: 1 }}>
          <Button size="small" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
