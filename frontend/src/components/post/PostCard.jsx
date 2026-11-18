import { useState } from 'react';
import {
  Alert, Button, Card, Dialog, DialogActions, DialogContent, DialogTitle,
  Divider, IconButton, ListItemIcon, Menu, MenuItem, Typography,
} from '@mui/material';
import { Bookmark, Ellipsis, Flag, Pencil, Trash2 } from 'lucide-react';
import { useDeletePost } from '../../hooks/usePosts';
import { useToggleSave } from '../../hooks/useInteractions';
import { getErrorMessage } from '../../utils/errors';
import PostComposerDialog from './PostComposerDialog';
import PostHeader from './PostHeader';
import PostContent from './PostContent';
import SharedPostEmbed from './SharedPostEmbed';
import PostActions from './PostActions';
import CommentSection from './CommentSection';
import ShareDialog from './ShareDialog';
import ReportDialog from '../report/ReportDialog';

export default function PostCard({ post, detail = false, onDeleted, hideGroup = false }) {
  const isShare = post.postType === 'SHARE';
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [showComments, setShowComments] = useState(detail);
  const [reporting, setReporting] = useState(false);
  const deletePost = useDeletePost();
  const toggleSave = useToggleSave();

  const handleDelete = () =>
    deletePost.mutate(post.id, {
      onSuccess: () => {
        setConfirmDelete(false);
        onDeleted?.();
      },
    });

  return (
    <Card component="article" sx={{ overflow: 'hidden' }}>
      <PostHeader
        post={post}
        hideGroup={hideGroup}
        action={(
          <IconButton aria-label="Tùy chọn bài viết" onClick={(e) => setMenuAnchor(e.currentTarget)}>
            <Ellipsis size={20} />
          </IconButton>
        )}
      />

      {post.status === 'HIDDEN' && (
        <Alert severity="warning" sx={{ mx: 2, mb: 1 }}>
          Bài viết này đã bị quản trị viên ẩn do vi phạm quy định. Chỉ bạn nhìn thấy bài viết này.
        </Alert>
      )}

      {isShare ? (
        <>
          {post.content && (
            <Typography sx={{ px: 2, pb: 1.5, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
              {post.content}
            </Typography>
          )}
          <SharedPostEmbed original={post.originalPost} />
        </>
      ) : (
        <PostContent post={post} full={detail} />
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
        {post.mine && (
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
        {post.canDelete && (
          <MenuItem onClick={() => { setMenuAnchor(null); setConfirmDelete(true); }} sx={{ color: 'error.main' }}>
            <ListItemIcon sx={{ color: 'inherit' }}><Trash2 size={18} /></ListItemIcon>
            Xóa
          </MenuItem>
        )}
      </Menu>

      <ReportDialog open={reporting} onClose={() => setReporting(false)} targetType="POST" targetId={post.id} />

      {isShare
        ? <ShareDialog open={editing} onClose={() => setEditing(false)} share={post} />
        : <PostComposerDialog open={editing} post={post} onClose={() => setEditing(false)} />}

      <Dialog open={confirmDelete} onClose={() => setConfirmDelete(false)}>
        <DialogTitle>Xóa bài viết?</DialogTitle>
        <DialogContent>
          Bài viết sẽ bị xóa khỏi bảng tin và trang cá nhân của bạn.
          {deletePost.isError && <Alert severity="error" sx={{ mt: 2 }}>{getErrorMessage(deletePost.error)}</Alert>}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setConfirmDelete(false)}>Hủy</Button>
          <Button color="error" onClick={handleDelete} disabled={deletePost.isPending}>Xóa</Button>
        </DialogActions>
      </Dialog>
    </Card>
  );
}
