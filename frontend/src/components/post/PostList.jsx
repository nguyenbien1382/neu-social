import { Alert, Box, CircularProgress, Stack, Typography } from '@mui/material';
import { useInfiniteScroll } from '../../hooks/useInfiniteScroll';
import { getErrorMessage } from '../../utils/errors';
import PostCard from './PostCard';

export default function PostList({ query, emptyText, hideGroup = false }) {
  const sentinelRef = useInfiniteScroll(query);

  if (query.isLoading) return <Box sx={{ textAlign: 'center', py: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error">{getErrorMessage(query.error)}</Alert>;

  const posts = query.data?.pages.flatMap((p) => p.items) ?? [];
  if (posts.length === 0) {
    return <Typography color="text.secondary" sx={{ textAlign: 'center', py: 3 }}>{emptyText}</Typography>;
  }

  return (
    <Stack spacing={2}>
      {posts.map((post) => <PostCard key={post.id} post={post} hideGroup={hideGroup} />)}
      <Box ref={sentinelRef} sx={{ height: 1 }} />
      {query.isFetchingNextPage && <Box sx={{ textAlign: 'center' }}><CircularProgress size={24} /></Box>}
      {!query.hasNextPage && (
        <Typography variant="body2" color="text.secondary" sx={{ textAlign: 'center' }}>Bạn đã xem hết bài viết.</Typography>
      )}
    </Stack>
  );
}
