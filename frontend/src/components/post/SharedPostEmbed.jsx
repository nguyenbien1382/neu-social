import { Box, Typography } from '@mui/material';
import PostHeader from './PostHeader';
import PostContent from './PostContent';

export default function SharedPostEmbed({ original }) {
  const frame = { mx: 2, mb: 1.5, border: 1, borderColor: 'divider', borderRadius: 3, overflow: 'hidden',
                  bgcolor: 'background.paper' };

  if (!original) {
    return (
      <Box sx={{ ...frame, p: 2, bgcolor: 'action.hover' }}>
        <Typography sx={{ fontWeight: 600 }}>Nội dung này hiện không khả dụng</Typography>
        <Typography variant="body2" color="text.secondary">
          Bài viết gốc có thể đã bị xóa, bị ẩn hoặc bạn không có quyền xem.
        </Typography>
      </Box>
    );
  }

  return (
    <Box sx={frame}>
      <PostHeader post={original} />
      <PostContent post={original} />
    </Box>
  );
}
