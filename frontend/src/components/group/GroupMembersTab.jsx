import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert, Avatar, Box, Button, Chip, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle,
  List, ListItem, ListItemAvatar, ListItemButton, ListItemText, Stack,
} from '@mui/material';
import { useAuth } from '../../context/AuthContext';
import { useGroupAction, useGroupMembers } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';

export default function GroupMembersTab({ group }) {
  const { user } = useAuth();
  const query = useGroupMembers(group.id);
  const action = useGroupAction(group.id);
  const [confirm, setConfirm] = useState(null);    // { type: 'transferOwner' | 'removeMember', member }
  const isOwner = group.myRole === 'OWNER';

  if (query.isLoading) return <Box sx={{ textAlign: 'center', py: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error">{getErrorMessage(query.error)}</Alert>;
  const members = query.data.pages.flatMap((p) => p.items);

  const runConfirmed = () =>
    action.mutate({ action: confirm.type, accountId: confirm.member.user.id },
                  { onSettled: () => setConfirm(null) });

  return (
    <>
      <List>
        {members.map((m) => (
          <ListItem key={m.user.id} disablePadding
            secondaryAction={isOwner && m.user.id !== user.id && (
              <Stack direction="row" spacing={1}>
                <Button size="small" onClick={() => setConfirm({ type: 'transferOwner', member: m })}>
                  Chuyển quyền quản trị
                </Button>
                <Button size="small" color="error" onClick={() => setConfirm({ type: 'removeMember', member: m })}>
                  Xóa khỏi nhóm
                </Button>
              </Stack>
            )}>
            <ListItemButton component={RouterLink} to={`/users/${m.user.id}`}>
              <ListItemAvatar><Avatar src={m.user.avatarUrl ?? undefined}>{m.user.fullName?.[0]}</Avatar></ListItemAvatar>
              <ListItemText
                primary={<>{m.user.fullName} {m.role === 'OWNER' && <Chip size="small" color="primary" label="Quản trị nhóm" />}</>}
                secondary={`Tham gia ${new Date(m.joinedAt).toLocaleDateString('vi-VN')}`} />
            </ListItemButton>
          </ListItem>
        ))}
      </List>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center' }}><Button onClick={() => query.fetchNextPage()}>Xem thêm</Button></Box>
      )}

      <Dialog open={Boolean(confirm)} onClose={() => setConfirm(null)}>
        {confirm && (
          <>
            <DialogTitle>
              {confirm.type === 'transferOwner' ? 'Chuyển quyền quản trị?' : 'Xóa thành viên?'}
            </DialogTitle>
            <DialogContent>
              {confirm.type === 'transferOwner'
                ? `${confirm.member.user.fullName} sẽ trở thành quản trị nhóm. Bạn sẽ là thành viên thường.`
                : `${confirm.member.user.fullName} sẽ bị xóa khỏi nhóm.`}
            </DialogContent>
            <DialogActions>
              <Button onClick={() => setConfirm(null)}>Hủy</Button>
              <Button color={confirm.type === 'removeMember' ? 'error' : 'primary'}
                      disabled={action.isPending} onClick={runConfirmed}>
                Xác nhận
              </Button>
            </DialogActions>
          </>
        )}
      </Dialog>
    </>
  );
}
