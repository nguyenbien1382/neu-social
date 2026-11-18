import { Box } from '@mui/material';
import PageHeader from '../components/ui/PageHeader';
import QuestionsBoard from '../components/post/QuestionsBoard';

export default function QuestionsPage() {
  return (
    <Box sx={{ maxWidth: 680, mx: 'auto' }}>
      <PageHeader title="Hỏi đáp"
                  subtitle="Đặt câu hỏi về bài học và chọn câu trả lời hay nhất để đánh dấu đã giải quyết." />
      <QuestionsBoard />
    </Box>
  );
}
