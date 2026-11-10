import { useState } from 'react';
import {
  Alert, Button, Card, Dialog, DialogActions, DialogContent, DialogTitle,
  Divider, IconButton, Menu, MenuItem, Typography,
} from '@mui/material';
import MoreHorizIcon from '@mui/icons-material/MoreHoriz';
import { useDeletePost } from '../../hooks/usePosts';
import { getErrorMessage } from '../../utils/errors';
import PostComposerDialog from './PostComposerDialog';
import PostHeader from './PostHeader';
import PostContent from './PostContent';
import SharedPostEmbed from './SharedPostEmbed';
import PostActions from './PostActions';
import CommentSection from './CommentSection';
import ShareDialog from './ShareDialog';

export default function PostCard({ post, detail = false, onDeleted, hideGroup = false }) {
  const isShare = post.postType === 'SHARE';
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [editing, setEditing] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [showComments, setShowComments] = useState(detail);
  const deletePost = useDeletePost();

  const handleDelete = () =>
    deletePost.mutate(post.id, {
      onSuccess: () => {
        setConfirmDelete(false);
        onDeleted?.();
      },
    });

  return (
    <Card>
      <PostHeader
        post={post}
        hideGroup={hideGroup}
        action={(post.mine || post.canDelete) && (
          <IconButton onClick={(e) => setMenuAnchor(e.currentTarget)}><MoreHorizIcon /></IconButton>
        )}
      />

      {post.status === 'HIDDEN' && (
        <Alert severity="warning" sx={{ mx: 2, mb: 1 }}>Bài viết này đã bị quản trị viên ẩn.</Alert>
      )}

      {isShare ? (
        <>
          {post.content && (
            <Typography sx={{ px: 2, pb: 1, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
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

      <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}>
        {post.mine && <MenuItem onClick={() => { setMenuAnchor(null); setEditing(true); }}>Chỉnh sửa</MenuItem>}
        {post.canDelete && (
          <MenuItem onClick={() => { setMenuAnchor(null); setConfirmDelete(true); }} sx={{ color: 'error.main' }}>
            Xóa
          </MenuItem>
        )}
      </Menu>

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
