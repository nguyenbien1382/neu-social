import { Link as RouterLink } from 'react-router-dom';
import { Box, ButtonBase, Paper, Skeleton, Stack, Typography } from '@mui/material';
import { Hash } from 'lucide-react';
import { useTrendingHashtags } from '../../hooks/usePosts';

/** Hashtags used most in public posts over the last 7 days. Hidden when there are none. */
export default function TrendingHashtags({ limit = 8 }) {
  const { data = [], isLoading } = useTrendingHashtags();
  if (!isLoading && data.length === 0) return null;

  return (
    <Paper component="section" sx={{ p: 2 }}>
      <Typography variant="subtitle2" component="h2" sx={{ mb: 0.25 }}>Xu hướng</Typography>
      <Typography variant="caption" color="text.secondary" component="p" sx={{ mb: 1 }}>
        Hashtag nổi bật 7 ngày qua
      </Typography>
      {isLoading && [0, 1, 2].map((i) => <Skeleton key={i} height={28} />)}
      <Stack spacing={0.25} sx={{ mx: -1 }}>
        {data.slice(0, limit).map(({ tag, count }) => (
          <ButtonBase key={tag} component={RouterLink} to={`/hashtags/${encodeURIComponent(tag.replace(/^#/, ''))}`}
                      sx={{ justifyContent: 'flex-start', gap: 1.25, px: 1, py: 0.75, borderRadius: 2,
                            transition: 'background-color 160ms', '&:hover': { bgcolor: 'action.hover' } }}>
            <Box sx={{ width: 30, height: 30, borderRadius: 2, display: 'grid', placeItems: 'center', flexShrink: 0,
                       bgcolor: 'surface.sage', color: 'primary.dark' }}>
              <Hash size={16} />
            </Box>
            <Box sx={{ minWidth: 0, textAlign: 'left' }}>
              <Typography variant="body2" noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>
                {tag.replace(/^#/, '')}
              </Typography>
              <Typography variant="caption" color="text.secondary">{count} bài viết</Typography>
            </Box>
          </ButtonBase>
        ))}
      </Stack>
    </Paper>
  );
}
