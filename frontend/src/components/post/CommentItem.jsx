import { lazy, useState } from 'react';
import {
  Alert, Box, Button, ButtonBase, Dialog, DialogActions, DialogContent, DialogTitle,
  IconButton, Link, Stack, Typography,
} from '@mui/material';
import { CircleCheck, ThumbsUp, X } from 'lucide-react';
import { useCommentMutations, useReplies, useToggleCommentLike } from '../../hooks/useInteractions';
import { useAcceptAnswer } from '../../hooks/usePosts';
import { getErrorMessage } from '../../utils/errors';
import RelativeTime from '../ui/RelativeTime';
import { AuthorAvatar, AuthorLink } from './Author';
import CommentInput from './CommentInput';
import RichText from '../ui/RichText';
import LoadOnOpen from '../ui/LoadOnOpen';
import { ErrorState, LoadingState } from '../ui/States';

const ReportDialog = lazy(() => import('../report/ReportDialog'));

const ActionLink = ({ children, onClick, active = false, disabled = false }) => (
  <Link component="button" type="button" variant="caption" underline="hover" disabled={disabled}
        color={active ? 'primary.dark' : 'text.secondary'} onClick={onClick} aria-pressed={active || undefined}
        sx={{ fontWeight: active ? 700 : 600, transition: 'color 160ms', '&:hover': { color: 'primary.dark' },
              '&:disabled': { opacity: 0.5, pointerEvents: 'none' } }}>
    {children}
  </Link>
);

// Same limit as the backend (CommentService.MAX_DEPTH): 1 = top level, 3 = reply to a reply to a reply
const MAX_DEPTH = 3;
const AVATAR_SIZE = { 1: 36, 2: 28, 3: 24 };

export default function CommentItem({ comment, post, depth = 1, onReplyTo }) {
  const canHaveReplies = depth < MAX_DEPTH;
  const { create, update, remove } = useCommentMutations(post.id);
  const toggleLike = useToggleCommentLike(post.id);
  const accept = useAcceptAnswer();

  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [showReplies, setShowReplies] = useState(false);
  const [replyTarget, setReplyTarget] = useState(null);   // { id, name }, levels 1 and 2 only
  const [viewingImage, setViewingImage] = useState(false);
  const [reporting, setReporting] = useState(false);

  const avatarSize = AVATAR_SIZE[depth];
  // The backend names anonymous authors "Ẩn danh"; comments show a fuller label
  const authorName = comment.anonymous ? 'Người dùng ẩn danh' : (comment.author?.fullName ?? 'Người dùng');

  // Levels 1 and 2 open their own reply box; level 3 asks its level-2 parent to open one,
  // because the backend stores a reply to a level-3 comment under that parent
  const openReply = (target) => {
    setShowReplies(true);
    setReplyTarget(target);
  };
  const handleReplyClick = () => {
    // A named author becomes a real mention in the reply; an anonymous one stays plain text
    const target = { id: comment.id, name: authorName, authorId: comment.anonymous ? null : comment.author?.id };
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
              {comment.accepted && (
                <Typography variant="caption" sx={{ display: 'flex', alignItems: 'center', gap: 0.5, mb: 0.25,
                                                    color: 'success.main', fontWeight: 700 }}>
                  <CircleCheck size={14} /> Câu trả lời được chọn
                </Typography>
              )}
              <Box sx={{ position: 'relative', display: 'inline-block', maxWidth: '100%', bgcolor: 'surface.muted',
                         borderRadius: '4px 16px 16px 16px', px: 1.5, py: 1,
                         ...(comment.accepted && { border: 2, borderColor: 'success.main' }) }}>
                <AuthorLink author={{ ...comment.author, fullName: authorName }} anonymous={comment.anonymous}
                            variant="body2" sx={{ fontWeight: 600, color: 'secondary.main' }} />
                <RichText text={comment.content} variant="body2" />
                {comment.likeCount > 0 && (
                  <Box sx={{ position: 'absolute', right: -8, bottom: -10, display: 'inline-flex', alignItems: 'center',
                             gap: 0.5, px: 0.75, py: 0.125, borderRadius: 3, bgcolor: 'background.paper', boxShadow: 1,
                             fontSize: 12, color: 'text.secondary' }}>
                    <Box component="span" aria-hidden="true" sx={{ display: 'inline-flex', color: 'primary.dark' }}>
                      <ThumbsUp size={12} fill="currentColor" />
                    </Box>
                    <Box component="span" aria-hidden="true">{comment.likeCount}</Box>
                    <Box component="span" className="visually-hidden">{comment.likeCount} lượt thích</Box>
                  </Box>
                )}
              </Box>
              {comment.image && (
                <Box sx={{ mt: 0.5 }}>
                  <ButtonBase component="button" type="button" aria-label={`Xem ảnh ${comment.image.originalName}`}
                              onClick={() => setViewingImage(true)}
                              sx={{ display: 'block', borderRadius: 1.5, overflow: 'hidden', cursor: 'zoom-in' }}>
                    <Box component="img" src={comment.image.url} alt={comment.image.originalName}
                         loading="lazy" decoding="async"
                         sx={{ display: 'block', maxWidth: 240, maxHeight: 280, objectFit: 'cover' }} />
                  </ButtonBase>
                </Box>
              )}
              <Stack direction="row" spacing={1.5} useFlexGap sx={{ alignItems: 'center', flexWrap: 'wrap', ml: 0.5, mt: 0.5 }}>
                <Typography variant="caption" color="text.secondary">
                  <RelativeTime value={comment.createdAt} />{comment.updatedAt && ' · đã chỉnh sửa'}
                  {comment.anonymous && comment.canEdit && ' · bạn bình luận ẩn danh'}
                </Typography>
                <ActionLink onClick={() => toggleLike.mutate(comment)} active={comment.likedByMe}>
                  {comment.likedByMe ? 'Đã thích' : 'Thích'}
                </ActionLink>
                <ActionLink onClick={handleReplyClick}>Trả lời</ActionLink>
                {comment.canAccept && !comment.accepted && (
                  <ActionLink disabled={accept.isPending}
                              onClick={() => accept.mutate({ postId: post.id, commentId: comment.id })}>
                    Chọn làm câu trả lời
                  </ActionLink>
                )}
                {comment.accepted && post.mine && post.status !== 'HIDDEN' && (
                  <ActionLink disabled={accept.isPending}
                              onClick={() => accept.mutate({ postId: post.id, commentId: null })}>
                    Bỏ chọn câu trả lời
                  </ActionLink>
                )}
                {comment.canEdit && <ActionLink onClick={() => setEditing(true)}>Sửa</ActionLink>}
                {comment.canDelete && <ActionLink onClick={() => setConfirmDelete(true)}>Xóa</ActionLink>}
                {/* canEdit is true only for the author, so this hides "Báo cáo" on your own comments */}
                {!comment.canEdit && <ActionLink onClick={() => setReporting(true)}>Báo cáo</ActionLink>}
              </Stack>
              {accept.isError && (
                <Typography variant="caption" color="error" component="p" sx={{ ml: 0.5, mt: 0.25 }}>
                  {getErrorMessage(accept.error)}
                </Typography>
              )}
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
                initialMentions={replyTarget.authorId ? [{ name: replyTarget.name, id: replyTarget.authorId }] : []}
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
        <Dialog open={viewingImage} onClose={() => setViewingImage(false)} maxWidth="lg"
                aria-label={`Xem ảnh ${comment.image.originalName}`}>
          <Box sx={{ position: 'relative', bgcolor: 'common.black' }}>
            <IconButton aria-label="Đóng" onClick={() => setViewingImage(false)}
                        sx={{ position: 'absolute', top: 8, right: 8, zIndex: 1, color: 'common.white',
                              bgcolor: 'overlay.main', '&:hover': { bgcolor: 'overlay.strong' } }}>
              <X size={20} />
            </IconButton>
            <Box component="img" src={comment.image.url} alt={comment.image.originalName}
                 sx={{ display: 'block', maxWidth: '100%', maxHeight: '90dvh', objectFit: 'contain' }} />
          </Box>
        </Dialog>
      )}

      <LoadOnOpen open={reporting}>
        <ReportDialog open={reporting} onClose={() => setReporting(false)}
                      targetType="COMMENT" targetId={comment.id} />
      </LoadOnOpen>

      {/* UC06 flow 3.5: confirm before deleting */}
      <Dialog open={confirmDelete} onClose={() => { if (!remove.isPending) { setConfirmDelete(false); remove.reset(); } }}>
        <DialogTitle>Xóa bình luận?</DialogTitle>
        <DialogContent>
          {remove.isError && <Alert severity="error" sx={{ mb: 1.5 }}>{getErrorMessage(remove.error)}</Alert>}
          {canHaveReplies && comment.replyCount > 0
            ? 'Bình luận này và các phản hồi của nó sẽ bị xóa.'
            : 'Bình luận sẽ bị xóa vĩnh viễn.'}
        </DialogContent>
        <DialogActions>
          <Button disabled={remove.isPending} onClick={() => { setConfirmDelete(false); remove.reset(); }}>Hủy</Button>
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
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;

  return (
    <Stack spacing={1} sx={{ mt: 1 }}>
      {replies.map((r) => <CommentItem key={r.id} comment={r} post={post} depth={depth} onReplyTo={onReplyTo} />)}
      {query.hasNextPage && (
        <ActionLink disabled={query.isFetchingNextPage} onClick={() => query.fetchNextPage()}>
          {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm phản hồi'}
        </ActionLink>
      )}
    </Stack>
  );
}
