import { useNavigate, useParams } from 'react-router-dom';
import { Box, Button, Paper, Typography } from '@mui/material';
import { ArrowLeft, FileX } from 'lucide-react';
import { usePost } from '../hooks/usePosts';
import PostCard from '../components/post/PostCard';
import { EmptyState, LoadingState } from '../components/ui/States';
import PageTitle from '../components/ui/PageTitle';

export default function PostDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { data: post, isLoading, isError } = usePost(id);

  // With no page to go back to (the link was opened directly), "back" goes to the feed
  const goBack = () => (window.history.length > 1 ? navigate(-1) : navigate('/'));

  return (
    <Box sx={{ maxWidth: 680, mx: 'auto' }}>
      <PageTitle>{post && !post.anonymous ? `Bài viết của ${post.author.fullName}` : 'Bài viết'}</PageTitle>
      <Typography component="h1" className="visually-hidden">
        {post && !post.anonymous ? `Bài viết của ${post.author.fullName}` : 'Chi tiết bài viết'}
      </Typography>
      <Button color="inherit" startIcon={<ArrowLeft size={18} />} onClick={goBack}
              sx={{ mb: 1.5, ml: -1, color: 'text.secondary' }}>
        Quay lại
      </Button>

      {isLoading && <LoadingState />}
      {!isLoading && (isError || !post) && (
        <Paper>
          <EmptyState icon={FileX} title="Không xem được bài viết"
                      description="Bài viết không tồn tại hoặc bạn không có quyền xem." />
        </Paper>
      )}
      {!isLoading && !isError && post && (
        <PostCard post={post} detail priority onDeleted={() => navigate('/', { replace: true })} />
      )}
    </Box>
  );
}
