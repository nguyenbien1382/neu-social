import { Box, Paper, Typography } from '@mui/material';
import { useParams } from 'react-router-dom';
import ConversationList from '../components/chat/ConversationList';
import ChatWindow from '../components/chat/ChatWindow';

export default function ChatPage() {
  const { id } = useParams();
  const conversationId = id ? Number(id) : null;

  return (
    <Paper variant="outlined" sx={{ display: 'flex', height: 'calc(100vh - 120px)', overflow: 'hidden' }}>
      <Box sx={{ width: 320, borderRight: 1, borderColor: 'divider', overflowY: 'auto', flexShrink: 0 }}>
        <ConversationList activeId={conversationId} />
      </Box>
      <Box sx={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
        {conversationId ? (
          <ChatWindow key={conversationId} conversationId={conversationId} />
        ) : (
          <Typography color="text.secondary" sx={{ m: 'auto' }}>
            Chọn một cuộc trò chuyện để bắt đầu
          </Typography>
        )}
      </Box>
    </Paper>
  );
}
