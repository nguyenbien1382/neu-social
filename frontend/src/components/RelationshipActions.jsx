import { useState } from 'react';
import {
  Alert, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle,
  IconButton, Menu, MenuItem, Stack, Typography,
} from '@mui/material';
import MoreHorizIcon from '@mui/icons-material/MoreHoriz';
import { useRelationship, useSocialAction } from '../hooks/useSocial';
import { getErrorMessage } from '../utils/errors';

const CONFIRM = {
  unfriend: {
    title: 'Hủy kết bạn?',
    text: 'Hai bạn sẽ không còn là bạn bè. Bạn có thể gửi lại lời mời sau.',
    button: 'Hủy kết bạn',
  },
  block: {
    title: 'Chặn người dùng này?',
    text: 'Người này sẽ không thể xem hồ sơ, kết bạn hay theo dõi bạn. Quan hệ bạn bè và theo dõi giữa hai người sẽ bị xóa.',
    button: 'Chặn',
  },
};

export default function RelationshipActions({ userId }) {
  const { data: rel } = useRelationship(userId);
  const action = useSocialAction(userId);
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [confirm, setConfirm] = useState(null);      // 'unfriend' | 'block' | null
  const [error, setError] = useState('');

  if (!rel || rel.status === 'SELF') return null;

  const busy = action.isPending;
  const run = (name) => {
    setError('');
    setMenuAnchor(null);
    setConfirm(null);
    action.mutate(name, { onError: (e) => setError(getErrorMessage(e)) });
  };
  const ask = (name) => {
    setMenuAnchor(null);
    setConfirm(name);
  };

  if (rel.status === 'BLOCKED') {
    return (
      <Stack spacing={1} sx={{ alignItems: 'flex-end' }}>
        <Button variant="outlined" onClick={() => run('unblock')} disabled={busy}>Bỏ chặn</Button>
        {error && <Alert severity="error">{error}</Alert>}
      </Stack>
    );
  }

  return (
    <Stack spacing={1} sx={{ alignItems: 'flex-end' }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
        {rel.status === 'NONE' && (
          <Button variant="contained" onClick={() => run('sendRequest')} disabled={busy}>Kết bạn</Button>
        )}
        {rel.status === 'PENDING_SENT' && (
          <Button variant="outlined" onClick={() => run('cancelRequest')} disabled={busy}>Hủy lời mời</Button>
        )}
        {rel.status === 'PENDING_RECEIVED' && (
          <>
            <Button variant="contained" onClick={() => run('accept')} disabled={busy}>Chấp nhận</Button>
            <Button variant="outlined" onClick={() => run('reject')} disabled={busy}>Từ chối</Button>
          </>
        )}
        {rel.status === 'FRIENDS' && <Chip label="Bạn bè" color="primary" variant="outlined" />}

        <Button variant="text" onClick={() => run(rel.following ? 'unfollow' : 'follow')} disabled={busy}>
          {rel.following ? 'Bỏ theo dõi' : 'Theo dõi'}
        </Button>

        <IconButton onClick={(e) => setMenuAnchor(e.currentTarget)} disabled={busy}>
          <MoreHorizIcon />
        </IconButton>
      </Stack>

      {rel.followedBy && <Typography variant="caption" color="text.secondary">Đang theo dõi bạn</Typography>}
      {error && <Alert severity="error">{error}</Alert>}

      <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}>
        {rel.status === 'FRIENDS' && <MenuItem onClick={() => ask('unfriend')}>Hủy kết bạn</MenuItem>}
        <MenuItem onClick={() => ask('block')} sx={{ color: 'error.main' }}>Chặn</MenuItem>
      </Menu>

      <Dialog open={Boolean(confirm)} onClose={() => setConfirm(null)}>
        {confirm && (
          <>
            <DialogTitle>{CONFIRM[confirm].title}</DialogTitle>
            <DialogContent>{CONFIRM[confirm].text}</DialogContent>
            <DialogActions>
              <Button onClick={() => setConfirm(null)}>Hủy</Button>
              <Button color="error" onClick={() => run(confirm)}>{CONFIRM[confirm].button}</Button>
            </DialogActions>
          </>
        )}
      </Dialog>
    </Stack>
  );
}
