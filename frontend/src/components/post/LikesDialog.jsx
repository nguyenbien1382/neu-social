import { Link as RouterLink } from 'react-router-dom';
import {
  Avatar, Box, Button, CircularProgress, Dialog, DialogContent, DialogTitle, List,
  ListItemAvatar, ListItemButton, ListItemText,
} from '@mui/material';
import { interactionApi } from '../../api/interactionApi';
import { useUserList } from '../../hooks/useSocial';

export default function LikesDialog({ open, onClose, postId }) {
  if (!open) return null;
  return <LikesBody onClose={onClose} postId={postId} />;
}

function LikesBody({ onClose, postId }) {
  const query = useUserList(['likers', postId], (page) => interactionApi.likers(postId, page));
  const items = query.data?.pages.flatMap((p) => p.items) ?? [];

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Người đã thích</DialogTitle>
      <DialogContent dividers sx={{ p: 0 }}>
        {query.isLoading ? (
          <Box sx={{ textAlign: 'center', p: 3 }}><CircularProgress size={24} /></Box>
        ) : (
          <List>
            {items.map(({ user }) => (
              <ListItemButton key={user.id} component={RouterLink} to={`/users/${user.id}`} onClick={onClose}>
                <ListItemAvatar><Avatar src={user.avatarUrl ?? undefined}>{user.fullName?.[0]}</Avatar></ListItemAvatar>
                <ListItemText primary={user.fullName} />
              </ListItemButton>
            ))}
          </List>
        )}
        {query.hasNextPage && (
          <Box sx={{ textAlign: 'center', pb: 1 }}>
            <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>Xem thêm</Button>
          </Box>
        )}
      </DialogContent>
    </Dialog>
  );
}
