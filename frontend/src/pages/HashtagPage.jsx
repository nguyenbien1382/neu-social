import { useParams } from 'react-router-dom';
import { Box, Stack } from '@mui/material';
import { useHashtagPosts } from '../hooks/usePosts';
import PageHeader from '../components/ui/PageHeader';
import PostList from '../components/post/PostList';
import TrendingHashtags from '../components/home/TrendingHashtags';

export default function HashtagPage() {
  const { tag: rawTag } = useParams();
  const tag = rawTag.replace(/^#/, '');
  const posts = useHashtagPosts(tag);

  return (
    <Box sx={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'center', gap: 3 }}>
      <Stack spacing={2} sx={{ flex: 1, minWidth: 0, maxWidth: 680 }}>
        <PageHeader title={`#${tag}`} subtitle="Các bài viết bạn xem được có gắn hashtag này, mới nhất ở trên."
                    sx={{ mb: 0 }} />
        <PostList key={tag} query={posts} emptyText={`Chưa có bài viết nào gắn #${tag}.`} />
      </Stack>
      <Box sx={{ display: { xs: 'none', lg: 'block' }, width: 300, flexShrink: 0, position: 'sticky', top: 88 }}>
        <TrendingHashtags />
      </Box>
    </Box>
  );
}
