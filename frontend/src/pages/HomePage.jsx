import { Box, Stack } from '@mui/material';
import { useFeed } from '../hooks/usePosts';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostList from '../components/post/PostList';

export default function HomePage() {
  const feed = useFeed();
  return (
    <Box sx={{ maxWidth: 680, mx: 'auto', mt: 3 }}>
      <Stack spacing={2}>
        <ComposerTrigger />
        <PostList query={feed}
                  emptyText="Chưa có bài viết nào. Hãy đăng bài đầu tiên, kết bạn hoặc theo dõi ai đó." />
      </Stack>
    </Box>
  );
}
