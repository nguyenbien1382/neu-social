import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, ListItemIcon, Menu, MenuItem, Stack, Typography,
} from '@mui/material';
import { LogOut, Pencil, Trash2, UserRoundPlus } from 'lucide-react';
import { useGroupAction } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import GroupFormDialog from './GroupFormDialog';
import InviteFriendsDialog from './InviteFriendsDialog';
import ReportDialog from '../report/ReportDialog';

const CONFIRM = {
  leave: { title: 'Rời nhóm?', text: 'Bạn sẽ không còn thấy bài viết của nhóm trên bảng tin.', button: 'Rời nhóm' },
  remove: { title: 'Xóa nhóm?', text: 'Nhóm và toàn bộ bài viết trong nhóm sẽ bị xóa. Không thể hoàn tác.', button: 'Xóa nhóm' },
};

const JOINED_LABEL = { OWNER: 'Quản lý nhóm', MODERATOR: 'Điều hành viên', MEMBER: 'Đã tham gia' };

export default function GroupActions({ group }) {
  const navigate = useNavigate();
  const action = useGroupAction(group.id);
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [editing, setEditing] = useState(false);
  const [inviting, setInviting] = useState(false);
  const [confirm, setConfirm] = useState(null);       // 'leave' | 'remove' | null
  const [error, setError] = useState('');
  const [reporting, setReporting] = useState(false);

  const isOwner = group.myRole === 'OWNER';
  const busy = action.isPending;

  const run = (name, onSuccess) => {
    setError('');
    setConfirm(null);
    setMenuAnchor(null);
    action.mutate({ action: name }, { onError: (e) => setError(getErrorMessage(e)), onSuccess });
  };
  const closeMenuThen = (fn) => () => { setMenuAnchor(null); fn(); };

  return (
    <Stack spacing={1} sx={{ alignItems: { xs: 'stretch', sm: 'flex-end' } }}>
      {group.myStatus === 'INVITED' && (
        <>
          {group.invitedBy && (
            <Typography variant="body2" color="text.secondary" sx={{ textAlign: { sm: 'right' } }}>
              <b>{group.invitedBy.fullName}</b> đã mời bạn tham gia nhóm
            </Typography>
          )}
          <Stack direction="row" spacing={1} sx={{ justifyContent: { sm: 'flex-end' } }}>
            <Button variant="contained" disabled={busy} onClick={() => run('acceptInvite')}>Chấp nhận lời mời</Button>
            <Button variant="outlined" disabled={busy} onClick={() => run('declineInvite')}>Từ chối</Button>
          </Stack>
        </>
      )}
      {group.myStatus === 'NONE' && (
        <Button variant="contained" disabled={busy} onClick={() => run('join')}>
          {group.requiresApproval ? 'Gửi yêu cầu tham gia' : 'Tham gia nhóm'}
        </Button>
      )}
      {group.myStatus === 'PENDING' && (
        <Button variant="outlined" disabled={busy} onClick={() => run('leave')}>Hủy yêu cầu</Button>
      )}
      {group.myStatus === 'JOINED' && (
        <Button variant="outlined" disabled={busy} onClick={(e) => setMenuAnchor(e.currentTarget)}>
          {JOINED_LABEL[group.myRole] ?? 'Đã tham gia'}
        </Button>
      )}
      {!isOwner && (
        <Button variant="text" color="error" size="small" onClick={() => setReporting(true)}>
          Báo cáo nhóm
        </Button>
      )}
      {error && <Alert severity="error">{error}</Alert>}

      <ReportDialog open={reporting} onClose={() => setReporting(false)} targetType="GROUP" targetId={group.id} />

      <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}>
        <MenuItem onClick={closeMenuThen(() => setInviting(true))}>
          <ListItemIcon><UserRoundPlus size={18} /></ListItemIcon>
          Mời bạn bè
        </MenuItem>
        {isOwner && (
          <MenuItem onClick={closeMenuThen(() => setEditing(true))}>
            <ListItemIcon><Pencil size={18} /></ListItemIcon>
            Chỉnh sửa nhóm
          </MenuItem>
        )}
        {isOwner && (
          <MenuItem sx={{ color: 'error.main' }} onClick={closeMenuThen(() => setConfirm('remove'))}>
            <ListItemIcon sx={{ color: 'inherit' }}><Trash2 size={18} /></ListItemIcon>
            Xóa nhóm
          </MenuItem>
        )}
        {!isOwner && (
          <MenuItem sx={{ color: 'error.main' }} onClick={closeMenuThen(() => setConfirm('leave'))}>
            <ListItemIcon sx={{ color: 'inherit' }}><LogOut size={18} /></ListItemIcon>
            Rời nhóm
          </MenuItem>
        )}
      </Menu>

      <GroupFormDialog open={editing} onClose={() => setEditing(false)} group={group} />
      <InviteFriendsDialog group={group} open={inviting} onClose={() => setInviting(false)} />

      <Dialog open={Boolean(confirm)} onClose={() => setConfirm(null)}>
        {confirm && (
          <>
            <DialogTitle>{CONFIRM[confirm].title}</DialogTitle>
            <DialogContent>{CONFIRM[confirm].text}</DialogContent>
            <DialogActions>
              <Button onClick={() => setConfirm(null)}>Hủy</Button>
              <Button color="error" disabled={busy}
                      onClick={() => run(confirm, confirm === 'remove'
                        ? () => navigate('/groups', { replace: true })
                        : undefined)}>
                {CONFIRM[confirm].button}
              </Button>
            </DialogActions>
          </>
        )}
      </Dialog>
    </Stack>
  );
}
