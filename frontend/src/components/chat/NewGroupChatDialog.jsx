import { useState } from 'react';
import {
  Alert, Avatar, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, Stack,
  TextField, Typography,
} from '@mui/material';
import { Check, Users } from 'lucide-react';
import { useAllFriends } from '../../hooks/useSocial';
import { useCreateGroupChat } from '../../hooks/useChat';
import { EmptyState, LoadingState } from '../ui/States';
import PickRow from '../ui/PickRow';

const MIN_MEMBERS = 2;
const MAX_FRIENDS = 49; // backend MAX_MEMBERS = 50 (creator + 49 friends)

export default function NewGroupChatDialog({ open, onClose, initialMemberId = null }) {
  const { data: friends = [], isLoading } = useAllFriends(open);
  const create = useCreateGroupChat();
  const [name, setName] = useState('');
  const [selected, setSelected] = useState(() => (initialMemberId ? [initialMemberId] : []));

  const toggle = (id) =>
    setSelected((s) => (s.includes(id) ? s.filter((x) => x !== id) : s.length < MAX_FRIENDS ? [...s, id] : s));

  const resetAndClose = () => {
    setName('');
    setSelected(initialMemberId ? [initialMemberId] : []);
    create.reset();
    onClose();
  };
  const requestClose = () => {
    if (!create.isPending) resetAndClose();
  };

  const enough = selected.length >= MIN_MEMBERS;

  return (
    <Dialog open={open} onClose={requestClose} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Tạo nhóm chat</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5, pt: 2 }}>
        {create.isError && (
          <Alert severity="error" sx={{ mb: 1.5, mx: 1 }}>
            {create.error.response?.data?.message ?? 'Không tạo được nhóm chat'}
          </Alert>
        )}
        <Box sx={{ px: 1 }}>
          <TextField fullWidth autoFocus label="Tên nhóm" value={name} disabled={create.isPending}
                     onChange={(e) => setName(e.target.value)} slotProps={{ htmlInput: { maxLength: 150 } }} />
        </Box>

        <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', px: 1, mt: 2, mb: 0.5 }}>
          <Typography variant="overline" color="text.secondary" component="h3">Chọn bạn bè</Typography>
          {/* Says how many are still missing, then turns teal when the group can be created */}
          <Typography variant="caption" sx={{ fontWeight: 600, color: enough ? 'primary.dark' : 'text.secondary' }}>
            {selected.length >= MAX_FRIENDS
              ? `Đã chọn tối đa ${MAX_FRIENDS} bạn`
              : enough ? `Đã chọn ${selected.length}` : `Đã chọn ${selected.length}/${MIN_MEMBERS} (ít nhất ${MIN_MEMBERS})`}
          </Typography>
        </Stack>

        {isLoading && <LoadingState compact />}
        {!isLoading && friends.length === 0 && (
          <EmptyState compact icon={Users} title="Bạn chưa có bạn bè nào"
                      description="Hãy kết bạn trước, sau đó bạn có thể thêm họ vào nhóm chat." />
        )}
        {friends.map((f) => {
          const checked = selected.includes(f.id);
          return (
            <PickRow key={f.id} onClick={() => toggle(f.id)} selected={checked}
                     avatar={<Avatar src={f.avatarUrl || undefined} sx={{ width: 38, height: 38 }}>{f.fullName?.[0]}</Avatar>}
                     primary={f.fullName}
                     // The row itself is the button (aria-pressed); this box only draws the tick
                     action={(
                       <Box aria-hidden
                            sx={{ width: 22, height: 22, borderRadius: 1.5, display: 'grid', placeItems: 'center',
                                  border: 1.5, color: 'common.white', transition: 'background-color 160ms, border-color 160ms',
                                  borderColor: checked ? 'primary.dark' : 'text.disabled',
                                  bgcolor: checked ? 'primary.dark' : 'background.paper' }}>
                         {checked && <Check size={15} strokeWidth={3} />}
                       </Box>
                     )} />
          );
        })}
      </DialogContent>
      <DialogActions>
        <Button onClick={requestClose} disabled={create.isPending}>Hủy</Button>
        <Button variant="contained"
                disabled={!name.trim() || !enough || create.isPending}
                onClick={() => create.mutate({ name: name.trim(), memberIds: selected }, { onSuccess: resetAndClose })}>
          {create.isPending ? 'Đang tạo...' : 'Tạo nhóm'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
