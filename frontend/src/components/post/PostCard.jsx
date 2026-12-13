import { lazy, useState } from 'react';
import {
  Alert, Button, Card, Dialog, DialogActions, DialogContent, DialogTitle,
  Divider, IconButton, ListItemIcon, Menu, MenuItem,
} from '@mui/material';
import { Bookmark, Ellipsis, Flag, Pencil, Pin, PinOff, Trash2 } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useDeletePost, usePinPost } from '../../hooks/usePosts';
import { useToggleSave } from '../../hooks/useInteractions';
import { getErrorMessage } from '../../utils/errors';
import PostHeader from './PostHeader';
import PostContent, { PostBadges } from './PostContent';
import RichText from '../ui/RichText';
import LoadOnOpen from '../ui/LoadOnOpen';
import SharedPostEmbed from './SharedPostEmbed';
import PostActions from './PostActions';
import CommentSection from './CommentSection';

// Opened from the ⋯ menu only, so they are downloaded the first time they are needed
const PostComposerDialog = lazy(() => import('./PostComposerDialog'));
const ShareDialog = lazy(() => import('./ShareDialog'));
const ReportDialog = lazy(() => import('../report/ReportDialog'));

export default function PostCard({ post, detail = false, onDeleted, hideGroup = false, priority = false, deferRender = false }) {
  const { user } = useAuth();
  const isShare = post.postType === 'SHARE';
  const isHidden = post.status === 'HIDDEN';
  const canEdit = post.mine && !isHidden;
  const canDelete = post.canDelete && (!isHidden || user?.role === 'ADMIN');
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [showComments, setShowComments] = useState(detail);
  const [reporting, setReporting] = useState(false);
  const deletePost = useDeletePost();
  const toggleSave = useToggleSave();
  const pin = usePinPost();

  const handleDelete = () =>
    deletePost.mutate(post.id, {
      onSuccess: () => {
        setConfirmDelete(false);
        onDeleted?.();
      },
    });

  return (
    <Card
      component="article"
      sx={{
        overflow: 'hidden',
        ...(deferRender && {
          contentVisibility: 'auto',
          containIntrinsicSize: 'auto none auto 360px',
        }),
      }}
    >
      <PostHeader
        post={post}
        hideGroup={hideGroup}
        action={(
          <IconButton aria-label="Tùy chọn bài viết" onClick={(e) => setMenuAnchor(e.currentTarget)}>
            <Ellipsis size={20} />
          </IconButton>
        )}
      />

      {pin.isError && (
        <Alert severity="error" onClose={() => pin.reset()} sx={{ mx: 2, mb: 1 }}>{getErrorMessage(pin.error)}</Alert>
      )}

      {post.status === 'HIDDEN' && (
        <Alert severity="warning" sx={{ mx: 2, mb: 1 }}>
          Bài viết này đã bị quản trị viên ẩn do vi phạm quy định. Chỉ bạn nhìn thấy bài viết này.
        </Alert>
      )}

      {isShare ? (
        <>
          {post.pinned && <PostBadges post={post} sx={{ px: 2 }} />}
          <RichText text={post.content} sx={{ px: 2, pb: 1.5 }} />
          <SharedPostEmbed original={post.originalPost} />
        </>
      ) : (
        <PostContent post={post} full={detail} priority={priority} />
      )}

      <PostActions post={post} onCommentClick={() => setShowComments(true)} />

      {showComments && (
        <>
          <Divider />
          <CommentSection post={post} autoFocus={!detail} />
        </>
      )}

      <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}
            anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
            transformOrigin={{ vertical: 'top', horizontal: 'right' }}>
        <MenuItem onClick={() => { setMenuAnchor(null); toggleSave.mutate({ post }); }}>
          <ListItemIcon><Bookmark size={18} fill={post.savedByMe ? 'currentColor' : 'none'} /></ListItemIcon>
          {post.savedByMe ? 'Bỏ lưu bài viết' : 'Lưu bài viết'}
        </MenuItem>
        {post.canPin && (
          <MenuItem disabled={pin.isPending} onClick={() => { setMenuAnchor(null); pin.mutate(post); }}>
            <ListItemIcon>{post.pinned ? <PinOff size={18} /> : <Pin size={18} />}</ListItemIcon>
            {post.pinned ? 'Bỏ ghim khỏi nhóm' : 'Ghim lên đầu nhóm'}
          </MenuItem>
        )}
        {canEdit && (
          <MenuItem onClick={() => { setMenuAnchor(null); setEditing(true); }}>
            <ListItemIcon><Pencil size={18} /></ListItemIcon>
            Chỉnh sửa
          </MenuItem>
        )}
        {!post.mine && (
          <MenuItem onClick={() => { setMenuAnchor(null); setReporting(true); }}>
            <ListItemIcon><Flag size={18} /></ListItemIcon>
            Báo cáo bài viết
          </MenuItem>
        )}
        {canDelete && (
          <MenuItem onClick={() => { setMenuAnchor(null); setConfirmDelete(true); }} sx={{ color: 'error.main' }}>
            <ListItemIcon sx={{ color: 'inherit' }}><Trash2 size={18} /></ListItemIcon>
            Xóa
          </MenuItem>
        )}
      </Menu>

      <LoadOnOpen open={reporting}>
        <ReportDialog open={reporting} onClose={() => setReporting(false)} targetType="POST" targetId={post.id} />
      </LoadOnOpen>

      <LoadOnOpen open={editing}>
        {isShare
          ? <ShareDialog open={editing} onClose={() => setEditing(false)} share={post} />
          : <PostComposerDialog open={editing} post={post} onClose={() => setEditing(false)} />}
      </LoadOnOpen>

      <Dialog open={confirmDelete} onClose={() => { if (!deletePost.isPending) { setConfirmDelete(false); deletePost.reset(); } }}>
        <DialogTitle>Xóa bài viết?</DialogTitle>
        <DialogContent>
          {post.mine
            ? 'Bài viết sẽ bị xóa khỏi bảng tin và trang cá nhân của bạn.'
            : 'Bạn đang xóa bài viết của một thành viên với quyền điều hành nhóm. Không thể hoàn tác.'}
          {deletePost.isError && <Alert severity="error" sx={{ mt: 2 }}>{getErrorMessage(deletePost.error)}</Alert>}
        </DialogContent>
        <DialogActions>
          <Button disabled={deletePost.isPending} onClick={() => { setConfirmDelete(false); deletePost.reset(); }}>Hủy</Button>
          <Button color="error" onClick={handleDelete} disabled={deletePost.isPending}>Xóa</Button>
        </DialogActions>
      </Dialog>
    </Card>
  );
}
