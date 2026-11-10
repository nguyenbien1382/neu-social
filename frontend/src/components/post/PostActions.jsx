import { useState } from 'react';
import { Button, Divider, Link, Stack, Typography } from '@mui/material';
import ThumbUpIcon from '@mui/icons-material/ThumbUp';
import ThumbUpOutlinedIcon from '@mui/icons-material/ThumbUpOutlined';
import ChatBubbleOutlineIcon from '@mui/icons-material/ChatBubbleOutlineOutlined';
import ShareOutlinedIcon from '@mui/icons-material/ShareOutlined';
import { useToggleLike } from '../../hooks/useInteractions';
import ShareDialog from './ShareDialog';
import LikesDialog from './LikesDialog';

export default function PostActions({ post, onCommentClick }) {
  const toggleLike = useToggleLike();
  const [sharing, setSharing] = useState(false);
  const [showLikers, setShowLikers] = useState(false);

  // The "Chia sẻ" button on a share shares the original (decision 7)
  const shareTarget = post.postType === 'SHARE' ? post.originalPost : post;
  const hasRightSide = post.commentCount > 0 || post.shareCount > 0;

  return (
    <>
      {(post.likeCount > 0 || hasRightSide) && (
        <Stack direction="row" sx={{ justifyContent: 'space-between', px: 2, py: 1 }}>
          {post.likeCount > 0 ? (
            <Link component="button" type="button" variant="body2" color="text.secondary"
                  underline="hover" onClick={() => setShowLikers(true)}>
              {post.likeCount} lượt thích
            </Link>
          ) : <span />}
          <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            {post.commentCount > 0 && (
              <Link component="button" type="button" variant="body2" color="text.secondary"
                    underline="hover" onClick={onCommentClick}>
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
      <Divider />
      <Stack direction="row" sx={{ px: 1 }}>
        <Button fullWidth color={post.likedByMe ? 'primary' : 'inherit'}
                startIcon={post.likedByMe ? <ThumbUpIcon /> : <ThumbUpOutlinedIcon />}
                onClick={() => toggleLike.mutate({ post })}>
          Thích
        </Button>
        <Button fullWidth color="inherit" startIcon={<ChatBubbleOutlineIcon />} onClick={onCommentClick}>
          Bình luận
        </Button>
        <Button fullWidth color="inherit" startIcon={<ShareOutlinedIcon />}
                disabled={!post.shareable} onClick={() => setSharing(true)}>
          Chia sẻ
        </Button>
      </Stack>

      <ShareDialog open={sharing} onClose={() => setSharing(false)} original={shareTarget} />
      <LikesDialog open={showLikers} onClose={() => setShowLikers(false)} postId={post.id} />
    </>
  );
}
