import { useState } from 'react';
import {
  Alert, Box, Button, Checkbox, Chip, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel,
  IconButton, ListItemIcon, Menu, MenuItem, TextField, Typography,
} from '@mui/material';
import { Crown, EllipsisVertical, ShieldCheck, ShieldMinus, UserRoundX } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useGroupAction, useGroupMembers } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import { ErrorState, LoadingState } from '../ui/States';
import UserRow from '../ui/UserRow';

const ROLE_CHIP = {
  OWNER: <Chip size="small" color="primary" label="Quản trị nhóm" />,
  MODERATOR: <Chip size="small" color="secondary" variant="outlined" label="Điều hành viên" />,
};

/**
 * Who may do what (backend rules): the owner manages everyone (roles, ownership, removal);
 * a moderator may only remove plain members. Nobody acts on themselves here.
 */
function actionsFor(viewerRole, member) {
  if (viewerRole === 'OWNER') {
    return [
      member.role === 'MODERATOR' ? 'demote' : 'promote',
      'transferOwner',
      'removeMember',
    ];
  }
  if (viewerRole === 'MODERATOR' && member.role === 'MEMBER') return ['removeMember'];
  return [];
}

const MENU = {
  promote: { label: 'Đặt làm điều hành viên', icon: ShieldCheck },
  demote: { label: 'Bỏ quyền điều hành', icon: ShieldMinus },
  transferOwner: { label: 'Chuyển quyền quản trị nhóm', icon: Crown },
  removeMember: { label: 'Xóa khỏi nhóm', icon: UserRoundX, danger: true },
};

export default function GroupMembersTab({ group }) {
  const { user } = useAuth();
  const query = useGroupMembers(group.id);
  const action = useGroupAction(group.id);
  const [menu, setMenu] = useState(null);          // { anchor, member }
  const [confirm, setConfirm] = useState(null);    // { type, member }
  const [ban, setBan] = useState(false);
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  const members = query.data.pages.flatMap((p) => p.items);

  const choose = (type) => {
    const { member } = menu;
    setMenu(null);
    setError('');
    if (type === 'promote' || type === 'demote') {
      action.mutate({ action: 'setRole', accountId: member.user.id, role: type === 'promote' ? 'MODERATOR' : 'MEMBER' },
        { onError: (e) => setError(getErrorMessage(e)) });
      return;
    }
    setBan(false);
    setReason('');
    setConfirm({ type, member });
  };

  const runConfirmed = () => {
    const args = confirm.type === 'removeMember'
      ? { action: 'removeMember', accountId: confirm.member.user.id, ban, reason: reason.trim() }
      : { action: 'transferOwner', accountId: confirm.member.user.id };
    action.mutate(args, {
      onError: (e) => setError(getErrorMessage(e)),
      onSettled: () => setConfirm(null),
    });
  };

  return (
    <>
      {error && <Alert severity="error" onClose={() => setError('')} sx={{ m: 1.5 }}>{error}</Alert>}
      {members.map((m) => {
        const options = m.user.id === user?.id ? [] : actionsFor(group.myRole, m);
        return (
          <UserRow key={m.user.id} user={m.user}
                   badge={ROLE_CHIP[m.role]}
                   secondary={`Tham gia ${new Date(m.joinedAt).toLocaleDateString('vi-VN')}`}
                   actions={options.length > 0 && (
                     <IconButton size="small" aria-label={`Tùy chọn cho ${m.user.fullName}`} disabled={action.isPending}
                                 onClick={(e) => setMenu({ anchor: e.currentTarget, member: m, options })}>
                       <EllipsisVertical size={18} />
                     </IconButton>
                   )} />
        );
      })}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', py: 1.5, borderTop: 1, borderColor: 'divider' }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}

      <Menu anchorEl={menu?.anchor} open={Boolean(menu)} onClose={() => setMenu(null)}>
        {menu?.options.map((type) => {
          const { label, icon: Icon, danger } = MENU[type];
          return (
            <MenuItem key={type} onClick={() => choose(type)} sx={danger ? { color: 'error.main' } : undefined}>
              <ListItemIcon sx={danger ? { color: 'inherit' } : undefined}><Icon size={18} /></ListItemIcon>
              {label}
            </MenuItem>
          );
        })}
      </Menu>

      <Dialog open={Boolean(confirm)} onClose={() => !action.isPending && setConfirm(null)} fullWidth maxWidth="xs">
        {confirm && (
          <>
            <DialogTitle>
              {confirm.type === 'transferOwner' ? 'Chuyển quyền quản trị?' : 'Xóa thành viên?'}
            </DialogTitle>
            <DialogContent>
              {confirm.type === 'transferOwner' ? (
                <Typography>
                  {confirm.member.user.fullName} sẽ trở thành quản trị nhóm. Bạn sẽ trở thành điều hành viên.
                </Typography>
              ) : (
                <>
                  <Typography>{confirm.member.user.fullName} sẽ bị xóa khỏi nhóm và nhận được thông báo.</Typography>
                  <FormControlLabel sx={{ mt: 1 }} label="Cấm tham gia lại nhóm"
                                    control={<Checkbox checked={ban} onChange={(e) => setBan(e.target.checked)} />} />
                  {ban && (
                    <TextField fullWidth size="small" label="Lý do (không bắt buộc)" value={reason}
                               onChange={(e) => setReason(e.target.value)} slotProps={{ htmlInput: { maxLength: 255 } }} />
                  )}
                </>
              )}
            </DialogContent>
            <DialogActions>
              <Button disabled={action.isPending} onClick={() => setConfirm(null)}>Hủy</Button>
              <Button color={confirm.type === 'removeMember' ? 'error' : 'primary'} variant="contained"
                      disabled={action.isPending} onClick={runConfirmed}>
                {confirm.type === 'removeMember' && ban ? 'Xóa và cấm' : 'Xác nhận'}
              </Button>
            </DialogActions>
          </>
        )}
      </Dialog>
    </>
  );
}
