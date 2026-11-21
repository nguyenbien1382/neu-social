import { useSearchParams } from 'react-router-dom';
import { Box, Paper, Stack, Tab, Tabs, Typography } from '@mui/material';
import { Bookmark, Sparkles, ThumbsUp, UserRoundCheck } from 'lucide-react';
import { useFeed } from '../hooks/usePosts';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostList from '../components/post/PostList';
import HomeRail from '../components/home/HomeRail';
import PageTitle from '../components/ui/PageTitle';

const FEEDS = {
  all: {
    label: 'Dành cho bạn', icon: Sparkles,
    empty: 'Chưa có bài viết nào. Hãy đăng bài đầu tiên, kết bạn hoặc theo dõi ai đó.',
  },
  following: {
    label: 'Đang theo dõi', icon: UserRoundCheck,
    empty: 'Chưa có bài viết nào từ bạn bè, người bạn theo dõi hoặc nhóm bạn tham gia.',
  },
  saved: {
    label: 'Đã lưu', icon: Bookmark,
    empty: 'Bạn chưa lưu bài viết nào. Nhấn biểu tượng dấu trang trên bài viết để lưu lại.',
  },
  liked: { label: 'Đã thích', icon: ThumbsUp, empty: 'Bạn chưa thích bài viết nào.' },
};

export default function HomePage() {
  // The tab is kept in the URL (/?feed=saved), so it survives a reload and the back button
  const [params, setParams] = useSearchParams();
  const kind = FEEDS[params.get('feed')] ? params.get('feed') : 'all';
  const feed = useFeed(kind);

  const changeFeed = (_, value) => setParams(value === 'all' ? {} : { feed: value });

  return (
    <Box sx={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'center', gap: 3 }}>
      <Stack spacing={2} sx={{ flex: 1, minWidth: 0, maxWidth: 680 }}>
        <PageTitle>{kind === 'all' ? 'Bảng tin' : FEEDS[kind].label}</PageTitle>
        <Typography component="h1" className="visually-hidden">
          {kind === 'all' ? 'Bảng tin' : FEEDS[kind].label}
        </Typography>
        {(kind === 'all' || kind === 'following') && <ComposerTrigger />}
        <Paper sx={{ px: 0.5 }}>
          <Tabs value={kind} onChange={changeFeed} variant="scrollable" allowScrollButtonsMobile
                aria-label="Chọn bảng tin">
            {Object.entries(FEEDS).map(([value, { label, icon: Icon }]) => (
              <Tab key={value} value={value} label={label} icon={<Icon size={17} />} iconPosition="start"
                   sx={{ gap: 0.5 }} />
            ))}
          </Tabs>
        </Paper>
        <PostList key={kind} query={feed} emptyText={FEEDS[kind].empty} />
      </Stack>
      <HomeRail />
    </Box>
  );
}
