import { Box, Button, Paper } from '@mui/material';
import { useNavigate, useParams } from 'react-router-dom';
import { MessagesSquare } from 'lucide-react';
import ConversationList from '../components/chat/ConversationList';
import ChatWindow from '../components/chat/ChatWindow';
import { EmptyState } from '../components/ui/States';
import PageTitle from '../components/ui/PageTitle';

export default function ChatPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const hasParam = id !== undefined;
  const isValidId = hasParam && /^\d+$/.test(id) && Number(id) > 0;
  const conversationId = isValidId ? Number(id) : null;
  const invalidId = hasParam && !isValidId;

  return (
    // Fills the space under the top bar; on phones also leaves room for the bottom navigation
    <Paper sx={{ display: 'flex', overflow: 'hidden',
                 height: { xs: 'calc(100dvh - 64px - 60px - 32px - env(safe-area-inset-bottom))',
                           md: 'calc(100dvh - 64px - 48px)' },
                 minHeight: 420 }}>
      {/* With a conversation open, ChatWindow sets the title to its name instead */}
      {!conversationId && <PageTitle>Tin nhắn</PageTitle>}
      {/* Phones show one pane at a time: the list, or the open conversation (which has a back button) */}
      <Box sx={{ display: { xs: hasParam ? 'none' : 'block', md: 'block' },
                 width: { xs: '100%', md: 320 }, borderRight: { md: 1 }, borderColor: { md: 'divider' },
                 overflowY: 'auto', flexShrink: 0 }}>
        <ConversationList activeId={conversationId} />
      </Box>
      <Box sx={{ display: { xs: hasParam ? 'flex' : 'none', md: 'flex' }, flex: 1, minWidth: 0,
                 flexDirection: 'column' }}>
        {conversationId ? (
          <ChatWindow key={conversationId} conversationId={conversationId} />
        ) : invalidId ? (
          <Box sx={{ m: 'auto' }}>
            <EmptyState icon={MessagesSquare} title="Không tìm thấy cuộc trò chuyện"
                        description="Liên kết cuộc trò chuyện không hợp lệ."
                        action={<Button variant="outlined" onClick={() => navigate('/messages')}>Về danh sách tin nhắn</Button>} />
          </Box>
        ) : (
          <Box sx={{ m: 'auto' }}>
            <EmptyState icon={MessagesSquare} title="Tin nhắn của bạn"
                        description="Chọn một cuộc trò chuyện để bắt đầu" />
          </Box>
        )}
      </Box>
    </Paper>
  );
}
