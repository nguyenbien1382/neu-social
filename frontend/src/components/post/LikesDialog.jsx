import { useNavigate } from 'react-router-dom';
import { Avatar, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material';
import { ThumbsUp } from 'lucide-react';
import { interactionApi } from '../../api/interactionApi';
import { useUserList } from '../../hooks/useSocial';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import PickRow from '../ui/PickRow';

export default function LikesDialog({ open, onClose, postId }) {
  if (!open) return null;
  return <LikesBody onClose={onClose} postId={postId} />;
}

function LikesBody({ onClose, postId }) {
  const navigate = useNavigate();
  const query = useUserList(['likers', postId], (page) => interactionApi.likers(postId, page));
  const items = query.data?.pages.flatMap((p) => p.items) ?? [];

  const openProfile = (user) => {
    onClose();
    navigate(`/users/${user.id}`);
  };

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Người đã thích</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5, py: 1.5 }}>
        {query.isLoading && <LoadingState compact />}
        {query.isError && <ErrorState compact error={query.error} onRetry={() => query.refetch()} />}
        {!query.isLoading && !query.isError && items.length === 0 && (
          <EmptyState compact icon={ThumbsUp} title="Chưa có lượt thích nào" />
        )}
        {items.map(({ user }) => (
          <PickRow key={user.id} onClick={() => openProfile(user)} primary={user.fullName}
                   avatar={<Avatar src={user.avatarUrl ?? undefined} sx={{ width: 38, height: 38 }}>{user.fullName?.[0]}</Avatar>} />
        ))}
        {query.hasNextPage && (
          <Box sx={{ textAlign: 'center', pt: 1 }}>
            <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
              {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
            </Button>
          </Box>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Đóng</Button>
      </DialogActions>
    </Dialog>
  );
}
