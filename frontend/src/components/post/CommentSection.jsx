import { Box, Button, Stack } from '@mui/material';
import { useCommentMutations, useComments } from '../../hooks/useInteractions';
import { ErrorState, LoadingState } from '../ui/States';
import CommentInput from './CommentInput';
import CommentItem from './CommentItem';

export default function CommentSection({ post, autoFocus }) {
  const query = useComments(post.id);
  const { create } = useCommentMutations(post.id);
  const comments = query.data?.pages.flatMap((p) => p.items) ?? [];

  return (
    <Box sx={{ px: 2, py: 2, bgcolor: 'background.paper' }}>
      <CommentInput autoFocus={autoFocus} canBeAnonymous={Boolean(post.group)}
                    onSubmit={(body) => create.mutateAsync(body)} />

      {query.isLoading && <LoadingState compact label="Đang tải bình luận..." />}
      {query.isError && <ErrorState compact error={query.error} onRetry={() => query.refetch()} />}

      <Stack spacing={1.5} sx={{ mt: 2 }}>
        {comments.map((c) => <CommentItem key={c.id} comment={c} post={post} />)}
      </Stack>

      {query.hasNextPage && (
        <Button size="small" sx={{ mt: 1 }} onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
          {query.isFetchingNextPage ? 'Đang tải...' : 'Xem bình luận cũ hơn'}
        </Button>
      )}
    </Box>
  );
}
