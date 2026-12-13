import { useState } from 'react';
import {
  Alert, Avatar, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, TextField,
} from '@mui/material';
import { Check, Users } from 'lucide-react';
import { useGroupAction, useInviteCandidates } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import { fold } from '../../utils/richText';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import PickRow from '../ui/PickRow';

const MAX_INVITES = 50; // matches backend @Size(max = 50)

// Why a friend can't be invited
const STATUS_LABEL = {
  MEMBER: 'Đã là thành viên', PENDING: 'Đang chờ duyệt', INVITED: 'Đã được mời', BANNED: 'Bị cấm khỏi nhóm',
};

export default function InviteFriendsDialog({ group, open, onClose }) {
  if (!open) return null;
  return <InviteBody group={group} onClose={onClose} />;
}

function InviteBody({ group, onClose }) {
  const query = useInviteCandidates(group.id, true);
  const action = useGroupAction(group.id);
  const [picked, setPicked] = useState([]);
  const [text, setText] = useState('');
  const [done, setDone] = useState(null);           // how many were invited

  // NOT_FRIEND rows aren't useful in a "invite your friends" list
  const candidates = (query.data ?? [])
    .filter((c) => c.status !== 'NOT_FRIEND')
    .filter((c) => fold(c.user.fullName).includes(fold(text.trim())));
  const toggle = (id) =>
    setPicked((cur) => (cur.includes(id) ? cur.filter((x) => x !== id) : cur.length < MAX_INVITES ? [...cur, id] : cur));

  const send = () => {
    setDone(null);
    action.mutate({ action: 'invite', accountIds: picked }, {
      onSuccess: (count) => { setDone(typeof count === 'number' ? count : picked.length); setPicked([]); },
    });
  };

  return (
    <Dialog open onClose={() => !action.isPending && onClose()} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Mời bạn bè vào {group.name}</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5 }}>
        {done !== null && <Alert severity="success" sx={{ mb: 1.5 }}>Đã gửi lời mời đến {done} người.</Alert>}
        {action.isError && <Alert severity="error" sx={{ mb: 1.5 }}>{getErrorMessage(action.error)}</Alert>}
        <TextField fullWidth size="small" label="Tìm bạn bè" value={text} onChange={(e) => setText(e.target.value)}
                   sx={{ mb: 1 }} />
        {query.isLoading && <LoadingState compact />}
        {query.isError && <ErrorState compact error={query.error} onRetry={() => query.refetch()} />}
        {query.data && candidates.length === 0 && (
          <EmptyState compact icon={Users} title={text ? 'Không tìm thấy bạn bè phù hợp' : 'Chưa có bạn bè để mời'} />
        )}
        {candidates.map(({ user, status }) => {
          const canInvite = status === 'CAN_INVITE';
          const selected = picked.includes(user.id);
          return (
            <PickRow key={user.id} primary={user.fullName} selected={selected}
                     onClick={canInvite ? () => toggle(user.id) : undefined}
                     avatar={<Avatar src={user.avatarUrl ?? undefined} sx={{ width: 36, height: 36 }}>{user.fullName?.[0]}</Avatar>}
                     action={canInvite
                       ? (
                         <Box aria-hidden sx={{ width: 20, height: 20, borderRadius: 1, border: 2,
                                                display: 'grid', placeItems: 'center',
                                                borderColor: selected ? 'primary.main' : 'text.disabled',
                                                bgcolor: selected ? 'primary.main' : 'transparent',
                                                color: 'common.white' }}>
                           {selected && <Check size={14} strokeWidth={2.5} />}
                         </Box>
                       )
                       : <Chip size="small" label={STATUS_LABEL[status] ?? status} />} />
          );
        })}
      </DialogContent>
      <DialogActions>
        <Box sx={{ flex: 1, pl: 1, color: 'text.secondary', fontSize: 14 }}>
          {picked.length > 0 && (picked.length >= MAX_INVITES ? `Đã chọn tối đa ${MAX_INVITES}` : `Đã chọn ${picked.length}`)}
        </Box>
        <Button onClick={onClose} disabled={action.isPending}>Đóng</Button>
        <Button variant="contained" disabled={picked.length === 0 || action.isPending} onClick={send}>
          Gửi lời mời
        </Button>
      </DialogActions>
    </Dialog>
  );
}
