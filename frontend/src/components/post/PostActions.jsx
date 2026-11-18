import { lazy, useState } from 'react';
import { Box, Button, Divider, IconButton, Link, Stack, Tooltip, Typography } from '@mui/material';
import { keyframes } from '@mui/material/styles';
import { Bookmark, MessageCircle, Share2, ThumbsUp } from 'lucide-react';
import { useToggleLike, useToggleSave } from '../../hooks/useInteractions';
import LoadOnOpen from '../ui/LoadOnOpen';

const ShareDialog = lazy(() => import('./ShareDialog'));
const LikesDialog = lazy(() => import('./LikesDialog'));

// A short "pop" when you like or save, so the tap feels acknowledged
const pop = keyframes`
  0% { transform: scale(1); }
  40% { transform: scale(1.28) rotate(-8deg); }
  100% { transform: scale(1); }
`;

const ACTION_SX = {
  flex: 1, minWidth: 0, py: 1, borderRadius: 2, color: 'text.secondary', fontWeight: 600,
  '&:hover': { bgcolor: 'action.hover', color: 'secondary.main' },
};

const STAT_LINK = { variant: 'body2', color: 'text.secondary', underline: 'hover' };

export default function PostActions({ post, onCommentClick }) {
  const toggleLike = useToggleLike();
  const toggleSave = useToggleSave();
  const [sharing, setSharing] = useState(false);
  const [showLikers, setShowLikers] = useState(false);
  // Animate only what was just clicked, not every liked post that scrolls into view
  const [popped, setPopped] = useState(null);       // 'like' | 'save' | null

  // The "Chia sẻ" button on a share shares the original (decision 7)
  const shareTarget = post.postType === 'SHARE' ? post.originalPost : post;
  const hasRightSide = post.commentCount > 0 || post.shareCount > 0;
  const popSx = (name) => (popped === name ? { animation: `${pop} 280ms ease-out` } : undefined);

  return (
    <>
      {(post.likeCount > 0 || hasRightSide) && (
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', px: 2, py: 1 }}>
          {post.likeCount > 0 ? (
            <Link component="button" type="button" {...STAT_LINK} onClick={() => setShowLikers(true)}
                  sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.75 }}>
              <Box component="span" sx={{ width: 20, height: 20, borderRadius: '50%', display: 'grid',
                                         placeItems: 'center', bgcolor: 'primary.dark', color: 'common.white' }}>
                <ThumbsUp size={11} fill="currentColor" />
              </Box>
              {post.likeCount} lượt thích
            </Link>
          ) : <span />}
          <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            {post.commentCount > 0 && (
              <Link component="button" type="button" {...STAT_LINK} onClick={onCommentClick}>
                {post.commentCount} bình luận
              </Link>
            )}
            {post.commentCount > 0 && post.shareCount > 0 && (
              <Typography variant="body2" color="text.secondary">·</Typography>
            )}
            {post.shareCount > 0 && (
              <Typography variant="body2" color="text.secondary">{post.shareCount} lượt chia sẻ</Typography>
            )}
          </Stack>
        </Stack>
      )}
      <Divider sx={{ mx: 2 }} />
      <Stack direction="row" spacing={0.5} sx={{ px: 1, py: 0.5, alignItems: 'center' }}>
        <Button aria-pressed={post.likedByMe}
                startIcon={(
                  <Box component="span" sx={{ display: 'inline-flex', ...popSx('like') }}>
                    <ThumbsUp size={18} fill={post.likedByMe ? 'currentColor' : 'none'} />
                  </Box>
                )}
                onClick={() => { setPopped(post.likedByMe ? null : 'like'); toggleLike.mutate({ post }); }}
                sx={{ ...ACTION_SX, ...(post.likedByMe && { color: 'primary.dark', '&:hover': { bgcolor: 'action.selected', color: 'primary.dark' } }) }}>
          Thích
        </Button>
        <Button startIcon={<MessageCircle size={18} />} onClick={onCommentClick} sx={ACTION_SX}>
          Bình luận
        </Button>
        <Button startIcon={<Share2 size={18} />} disabled={!post.shareable} onClick={() => setSharing(true)}
                sx={ACTION_SX}>
          Chia sẻ
        </Button>
        <Tooltip title={post.savedByMe ? 'Bỏ lưu bài viết' : 'Lưu bài viết'}>
          <IconButton aria-label={post.savedByMe ? 'Bỏ lưu bài viết' : 'Lưu bài viết'} aria-pressed={Boolean(post.savedByMe)}
                      onClick={() => { setPopped(post.savedByMe ? null : 'save'); toggleSave.mutate({ post }); }}
                      sx={{ color: post.savedByMe ? 'primary.dark' : 'text.secondary', ...popSx('save') }}>
            <Bookmark size={19} fill={post.savedByMe ? 'currentColor' : 'none'} />
          </IconButton>
        </Tooltip>
      </Stack>

      <LoadOnOpen open={sharing}>
        <ShareDialog open={sharing} onClose={() => setSharing(false)} original={shareTarget} />
      </LoadOnOpen>
      <LoadOnOpen open={showLikers}>
        <LikesDialog open={showLikers} onClose={() => setShowLikers(false)} postId={post.id} />
      </LoadOnOpen>
    </>
  );
}
