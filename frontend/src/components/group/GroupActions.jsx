import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, Menu, MenuItem, Stack,
} from '@mui/material';
import { useGroupAction } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import GroupFormDialog from './GroupFormDialog';
import ReportDialog from '../report/ReportDialog';

const CONFIRM = {
  leave: { title: 'Rời nhóm?', text: 'Bạn sẽ không còn thấy bài viết của nhóm trên bảng tin.', button: 'Rời nhóm' },
  remove: { title: 'Xóa nhóm?', text: 'Nhóm và toàn bộ bài viết trong nhóm sẽ bị xóa. Không thể hoàn tác.', button: 'Xóa nhóm' },
};

export default function GroupActions({ group }) {
  const navigate = useNavigate();
  const action = useGroupAction(group.id);
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [editing, setEditing] = useState(false);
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

  return (
    <Stack spacing={1} sx={{ alignItems: { xs: 'stretch', sm: 'flex-end' } }}>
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
          {isOwner ? 'Quản lý nhóm' : 'Đã tham gia'}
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
        {isOwner && <MenuItem onClick={() => { setMenuAnchor(null); setEditing(true); }}>Chỉnh sửa nhóm</MenuItem>}
        {isOwner && (
          <MenuItem sx={{ color: 'error.main' }} onClick={() => { setMenuAnchor(null); setConfirm('remove'); }}>
            Xóa nhóm
          </MenuItem>
        )}
        {!isOwner && (
          <MenuItem sx={{ color: 'error.main' }} onClick={() => { setMenuAnchor(null); setConfirm('leave'); }}>
            Rời nhóm
          </MenuItem>
        )}
      </Menu>

      <GroupFormDialog open={editing} onClose={() => setEditing(false)} group={group} />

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
