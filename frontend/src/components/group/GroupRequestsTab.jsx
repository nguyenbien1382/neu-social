import { Link as RouterLink } from 'react-router-dom';
import {
  Alert, Avatar, Box, Button, CircularProgress, List, ListItem, ListItemAvatar,
  ListItemButton, ListItemText, Stack, Typography,
} from '@mui/material';
import { useGroupAction, useGroupRequests } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';

export default function GroupRequestsTab({ group }) {
  const query = useGroupRequests(group.id);
  const action = useGroupAction(group.id);

  if (query.isLoading) return <Box sx={{ textAlign: 'center', py: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error">{getErrorMessage(query.error)}</Alert>;
  const requests = query.data.pages.flatMap((p) => p.items);
  if (requests.length === 0) return <Typography color="text.secondary" sx={{ py: 3 }}>Không có yêu cầu nào.</Typography>;

  return (
    <List>
      {requests.map(({ user, since }) => (
        <ListItem key={user.id} disablePadding
          secondaryAction={
            <Stack direction="row" spacing={1}>
              <Button size="small" variant="contained" disabled={action.isPending}
                      onClick={() => action.mutate({ action: 'approve', accountId: user.id })}>Duyệt</Button>
              <Button size="small" disabled={action.isPending}
                      onClick={() => action.mutate({ action: 'reject', accountId: user.id })}>Từ chối</Button>
            </Stack>
          }>
          <ListItemButton component={RouterLink} to={`/users/${user.id}`}>
            <ListItemAvatar><Avatar src={user.avatarUrl ?? undefined}>{user.fullName?.[0]}</Avatar></ListItemAvatar>
            <ListItemText primary={user.fullName}
                          secondary={`Gửi yêu cầu ${new Date(since).toLocaleDateString('vi-VN')}`} />
          </ListItemButton>
        </ListItem>
      ))}
    </List>
  );
}
