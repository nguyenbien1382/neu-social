import { useState } from 'react';
import {
  Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle,
} from '@mui/material';
import { useAuth } from '../../context/AuthContext';
import { useGroupAction, useGroupMembers } from '../../hooks/useGroups';
import { ErrorState, LoadingState } from '../ui/States';
import UserRow from '../ui/UserRow';

export default function GroupMembersTab({ group }) {
  const { user } = useAuth();
  const query = useGroupMembers(group.id);
  const action = useGroupAction(group.id);
  const [confirm, setConfirm] = useState(null);    // { type: 'transferOwner' | 'removeMember', member }
  const isOwner = group.myRole === 'OWNER';

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  const members = query.data.pages.flatMap((p) => p.items);

  const runConfirmed = () =>
    action.mutate({ action: confirm.type, accountId: confirm.member.user.id },
                  { onSettled: () => setConfirm(null) });

  return (
    <>
      {members.map((m) => (
        <UserRow key={m.user.id} user={m.user}
                 badge={m.role === 'OWNER' && <Chip size="small" color="primary" label="Quản trị nhóm" />}
                 secondary={`Tham gia ${new Date(m.joinedAt).toLocaleDateString('vi-VN')}`}
                 actions={isOwner && m.user.id !== user.id && (
                   <>
                     <Button size="small" variant="outlined" onClick={() => setConfirm({ type: 'transferOwner', member: m })}>
                       Chuyển quyền quản trị
                     </Button>
                     <Button size="small" color="error" onClick={() => setConfirm({ type: 'removeMember', member: m })}>
                       Xóa khỏi nhóm
                     </Button>
                   </>
                 )} />
      ))}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', py: 1.5, borderTop: 1, borderColor: 'divider' }}>
          <Button onClick={() => query.fetchNextPage()}>Xem thêm</Button>
        </Box>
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
