import { Box, Card, Paper, Skeleton, Stack, Typography } from '@mui/material';
import { Newspaper } from 'lucide-react';
import { useInfiniteScroll } from '../../hooks/useInfiniteScroll';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import PostCard from './PostCard';

/** Placeholder with the shape of a post, shown while the first page loads. */
function PostSkeleton({ withImage = false }) {
  return (
    <Card aria-hidden sx={{ p: 2 }}>
      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 2 }}>
        <Skeleton variant="circular" width={40} height={40} />
        <Box sx={{ flex: 1 }}>
          <Skeleton width="38%" height={18} />
          <Skeleton width="24%" height={14} />
        </Box>
      </Stack>
      <Skeleton height={16} />
      <Skeleton height={16} width="92%" />
      <Skeleton height={16} width="60%" />
      {withImage && <Skeleton variant="rounded" height={180} sx={{ mt: 2 }} />}
    </Card>
  );
}

/** exclude = ids already shown elsewhere on the page (e.g. a group's pinned posts above the list) */
export default function PostList({ query, emptyText, hideGroup = false, exclude }) {
  const sentinelRef = useInfiniteScroll(query);

  if (query.isLoading) {
    return (
      <Stack spacing={2} role="status" aria-label="Đang tải bài viết">
        <PostSkeleton withImage />
        <PostSkeleton />
      </Stack>
    );
  }
  const posts = (query.data?.pages.flatMap((p) => p.items) ?? []).filter((p) => !exclude?.has(p.id));
  if (query.isError && posts.length === 0) {
    return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;
  }
  if (posts.length === 0 && !exclude?.size) {
    return <Paper><EmptyState icon={Newspaper} description={emptyText} /></Paper>;
  }

  return (
    <Stack spacing={2}>
      {posts.map((post, index) => (
        <PostCard
          key={post.id}
          post={post}
          hideGroup={hideGroup}
          priority={index === 0}
          deferRender={index >= 2}
        />
      ))}
      <Box ref={sentinelRef} sx={{ height: 1 }} />
      {query.isFetchingNextPage && <LoadingState compact label="Đang tải thêm bài viết..." />}
      {query.isFetchNextPageError && (
        <Paper><ErrorState compact error={query.error} onRetry={() => query.fetchNextPage()} /></Paper>
      )}
      {!query.hasNextPage && !query.isFetchNextPageError && (
        <Typography variant="body2" color="text.secondary" sx={{ textAlign: 'center', py: 1 }}>
          Bạn đã xem hết bài viết.
        </Typography>
      )}
    </Stack>
  );
}
