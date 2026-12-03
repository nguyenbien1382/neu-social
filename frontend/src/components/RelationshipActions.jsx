import { useState } from 'react';
import {
  Alert, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle,
  IconButton, ListItemIcon, Menu, MenuItem, Stack, Typography,
} from '@mui/material';
import { Ban, Check, Ellipsis, Flag, UserRoundMinus, UserRoundPlus } from 'lucide-react';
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

/**
 * Friend / follow buttons and the ⋯ menu for someone else's profile.
 * extraButtons = more buttons on the same row, before ⋯ (e.g. "Nhắn tin").
 * onReport = adds "Báo cáo" to the ⋯ menu.
 */
export default function RelationshipActions({ userId, extraButtons, onReport }) {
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

  const blocked = rel.status === 'BLOCKED';
  const hasMenu = rel.status === 'FRIENDS' || Boolean(onReport) || !blocked;
  const report = () => {
    setMenuAnchor(null);
    onReport();
  };

  return (
    <Stack spacing={1} sx={{ alignItems: { xs: 'center', sm: 'flex-end' } }}>
      <Stack direction="row" spacing={1} useFlexGap
             sx={{ alignItems: 'center', flexWrap: 'wrap', justifyContent: { xs: 'center', sm: 'flex-end' } }}>
        {blocked && <Button variant="outlined" onClick={() => run('unblock')} disabled={busy}>Bỏ chặn</Button>}
        {rel.status === 'NONE' && (
          <Button variant="contained" startIcon={<UserRoundPlus size={17} />}
                  onClick={() => run('sendRequest')} disabled={busy}>
            Kết bạn
          </Button>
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
        {rel.status === 'FRIENDS' && <Chip label="Bạn bè" color="primary" icon={<Check size={15} />} sx={{ height: 36, px: 0.5, fontWeight: 600 }} />}

        {!blocked && (
          <Button variant={rel.following ? 'text' : 'outlined'} onClick={() => run(rel.following ? 'unfollow' : 'follow')} disabled={busy}>
            {rel.following ? 'Bỏ theo dõi' : 'Theo dõi'}
          </Button>
        )}

        {extraButtons}

        {hasMenu && (
          <IconButton aria-label="Tùy chọn khác" onClick={(e) => setMenuAnchor(e.currentTarget)} disabled={busy}
                      sx={{ border: 1, borderColor: 'divider', bgcolor: 'background.paper' }}>
            <Ellipsis size={20} />
          </IconButton>
        )}
      </Stack>

      {rel.followedBy && !blocked && <Typography variant="caption" color="text.secondary">Đang theo dõi bạn</Typography>}
      {error && <Alert severity="error">{error}</Alert>}

      {hasMenu && (
        <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}
              anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
              transformOrigin={{ vertical: 'top', horizontal: 'right' }}>
          {rel.status === 'FRIENDS' && (
            <MenuItem onClick={() => ask('unfriend')}>
              <ListItemIcon><UserRoundMinus size={18} /></ListItemIcon>
              Hủy kết bạn
            </MenuItem>
          )}
          {onReport && (
            <MenuItem onClick={report}>
              <ListItemIcon><Flag size={18} /></ListItemIcon>
              Báo cáo
            </MenuItem>
          )}
          {!blocked && (
            <MenuItem onClick={() => ask('block')} sx={{ color: 'error.main' }}>
              <ListItemIcon sx={{ color: 'inherit' }}><Ban size={18} /></ListItemIcon>
              Chặn
            </MenuItem>
          )}
        </Menu>
      )}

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
