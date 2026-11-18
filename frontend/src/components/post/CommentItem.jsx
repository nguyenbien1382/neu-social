import { useState } from 'react';
import {
  Box, Button, Dialog, DialogActions, DialogContent, DialogTitle,
  Link, Stack, Typography,
} from '@mui/material';
import { useCommentMutations, useReplies } from '../../hooks/useInteractions';
import { formatRelative } from '../../utils/time';
import { AuthorAvatar, AuthorLink } from './Author';
import CommentInput from './CommentInput';
import ReportDialog from '../report/ReportDialog';
import { LoadingState } from '../ui/States';

const ActionLink = ({ children, onClick }) => (
  <Link component="button" type="button" variant="caption" underline="hover"
        color="text.secondary" onClick={onClick}
        sx={{ fontWeight: 600, transition: 'color 160ms', '&:hover': { color: 'primary.dark' } }}>
    {children}
  </Link>
);

// Same limit as the backend (CommentService.MAX_DEPTH): 1 = top level, 3 = reply to a reply to a reply
const MAX_DEPTH = 3;
const AVATAR_SIZE = { 1: 36, 2: 28, 3: 24 };

export default function CommentItem({ comment, post, depth = 1, onReplyTo }) {
  const canHaveReplies = depth < MAX_DEPTH;
  const { create, update, remove } = useCommentMutations(post.id);

  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [showReplies, setShowReplies] = useState(false);
  const [replyTarget, setReplyTarget] = useState(null);   // { id, name }, levels 1 and 2 only
  const [viewingImage, setViewingImage] = useState(false);
  const [reporting, setReporting] = useState(false);

  const avatarSize = AVATAR_SIZE[depth];
  // The backend names anonymous authors "Ẩn danh"; comments show a fuller label
  const authorName = comment.anonymous ? 'Người dùng ẩn danh' : comment.author.fullName;

  // Levels 1 and 2 open their own reply box; level 3 asks its level-2 parent to open one,
  // because the backend stores a reply to a level-3 comment under that parent
  const openReply = (target) => {
    setShowReplies(true);
    setReplyTarget(target);
  };
  const handleReplyClick = () => {
    const target = { id: comment.id, name: authorName };
    if (canHaveReplies) openReply(target);
    else onReplyTo(target);
  };

  return (
    <Box>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'flex-start' }}>
        <AuthorAvatar author={comment.author} anonymous={comment.anonymous}
                      sx={{ width: avatarSize, height: avatarSize, fontSize: avatarSize / 2 }} />

        <Box sx={{ flexGrow: 1, minWidth: 0 }}>
          {editing ? (
            <CommentInput autoFocus initialValue={comment.content ?? ''} submitLabel="Lưu"
                          allowImage={false} allowEmpty={Boolean(comment.image)}
                          onCancel={() => setEditing(false)}
                          onSubmit={async ({ content }) => {
                            await update.mutateAsync({ id: comment.id, content });
                            setEditing(false);
                          }} />
          ) : (
            <>
              <Box sx={{ display: 'inline-block', maxWidth: '100%', bgcolor: 'surface.muted',
                         borderRadius: '4px 16px 16px 16px', px: 1.5, py: 1 }}>
                <AuthorLink author={{ ...comment.author, fullName: authorName }} anonymous={comment.anonymous}
                            variant="body2" sx={{ fontWeight: 600, color: 'secondary.main' }} />
                {comment.content && (
                  <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
                    {comment.content}
                  </Typography>
                )}
              </Box>
              {comment.image && (
                <Box sx={{ mt: 0.5 }}>
                  <Box component="img" src={comment.image.url} alt={comment.image.originalName}
                       loading="lazy" decoding="async" onClick={() => setViewingImage(true)}
                       sx={{ display: 'block', maxWidth: 240, maxHeight: 280, borderRadius: 1.5,
                             cursor: 'pointer', objectFit: 'cover' }} />
                </Box>
              )}
              <Stack direction="row" spacing={1.5} useFlexGap sx={{ alignItems: 'center', flexWrap: 'wrap', ml: 0.5, mt: 0.5 }}>
                <Typography variant="caption" color="text.secondary">
                  {formatRelative(comment.createdAt)}{comment.updatedAt && ' · đã chỉnh sửa'}
                  {comment.anonymous && comment.canEdit && ' · bạn bình luận ẩn danh'}
                </Typography>
                <ActionLink onClick={handleReplyClick}>Trả lời</ActionLink>
                {comment.canEdit && <ActionLink onClick={() => setEditing(true)}>Sửa</ActionLink>}
                {comment.canDelete && <ActionLink onClick={() => setConfirmDelete(true)}>Xóa</ActionLink>}
                {/* canEdit is true only for the author, so this hides "Báo cáo" on your own comments */}
                {!comment.canEdit && <ActionLink onClick={() => setReporting(true)}>Báo cáo</ActionLink>}
              </Stack>
            </>
          )}

          {canHaveReplies && comment.replyCount > 0 && !showReplies && (
            <Box sx={{ mt: 0.5 }}>
              <ActionLink onClick={() => setShowReplies(true)}>Xem {comment.replyCount} phản hồi</ActionLink>
            </Box>
          )}

          {canHaveReplies && showReplies && (
            <ReplyList comment={comment} post={post} depth={depth + 1} onReplyTo={openReply} />
          )}

          {canHaveReplies && replyTarget && (
            <Box sx={{ mt: 1 }}>
              <CommentInput
                key={replyTarget.id}
                autoFocus
                placeholder={`Trả lời ${replyTarget.name}...`}
                canBeAnonymous={Boolean(post.group)}
                initialValue={`@${replyTarget.name} `}
                onCancel={() => setReplyTarget(null)}
                onSubmit={async (body) => {
                  await create.mutateAsync({ ...body, parentId: replyTarget.id });
                  setReplyTarget(null);
                }} />
            </Box>
          )}
        </Box>
      </Stack>

      {comment.image && (
        <Dialog open={viewingImage} onClose={() => setViewingImage(false)} maxWidth="lg">
          <Box component="img" src={comment.image.url} alt={comment.image.originalName}
               sx={{ display: 'block', maxWidth: '100%', maxHeight: '90vh', objectFit: 'contain' }} />
        </Dialog>
      )}

      <ReportDialog open={reporting} onClose={() => setReporting(false)}
                    targetType="COMMENT" targetId={comment.id} />

      {/* UC06 flow 3.5: confirm before deleting */}
      <Dialog open={confirmDelete} onClose={() => setConfirmDelete(false)}>
        <DialogTitle>Xóa bình luận?</DialogTitle>
        <DialogContent>
          {canHaveReplies && comment.replyCount > 0
            ? 'Bình luận này và các phản hồi của nó sẽ bị xóa.'
            : 'Bình luận sẽ bị xóa vĩnh viễn.'}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setConfirmDelete(false)}>Hủy</Button>
          <Button color="error" disabled={remove.isPending}
                  onClick={() => remove.mutate(comment, { onSuccess: () => setConfirmDelete(false) })}>
            Xóa
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}

function ReplyList({ comment, post, depth, onReplyTo }) {
  const query = useReplies(comment.id);
  const replies = query.data?.pages.flatMap((p) => p.items) ?? [];

  if (query.isLoading) return <LoadingState compact size={18} />;

  return (
    <Stack spacing={1} sx={{ mt: 1 }}>
      {replies.map((r) => <CommentItem key={r.id} comment={r} post={post} depth={depth} onReplyTo={onReplyTo} />)}
      {query.hasNextPage && (
        <ActionLink onClick={() => query.fetchNextPage()}>Xem thêm phản hồi</ActionLink>
      )}
    </Stack>
  );
}
