import { useNavigate, useParams } from 'react-router-dom';
import { Alert, Box, CircularProgress } from '@mui/material';
import { usePost } from '../hooks/usePosts';
import PostCard from '../components/post/PostCard';

export default function PostDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { data: post, isLoading, isError } = usePost(id);

  if (isLoading) return <Box sx={{ textAlign: 'center', mt: 6 }}><CircularProgress /></Box>;
  if (isError || !post) {
    return <Alert severity="warning" sx={{ mt: 3 }}>Bài viết không tồn tại hoặc bạn không có quyền xem.</Alert>;
  }

  return (
    <Box sx={{ maxWidth: 680, mx: 'auto', mt: 3 }}>
      <PostCard post={post} detail onDeleted={() => navigate('/', { replace: true })} />
    </Box>
  );
}
