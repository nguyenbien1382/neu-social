import { useState } from 'react';
import {
  Alert, Button, Checkbox, Dialog, DialogActions, DialogContent, DialogTitle,
  List, ListItemButton, ListItemText, TextField, Typography,
} from '@mui/material';
import { useAllFriends } from '../../hooks/useSocial';
import { useCreateGroupChat } from '../../hooks/useChat';

export default function NewGroupChatDialog({ open, onClose }) {
  const { data: friends = [] } = useAllFriends(open);
  const create = useCreateGroupChat();
  const [name, setName] = useState('');
  const [selected, setSelected] = useState([]);

  const toggle = (id) =>
    setSelected((s) => (s.includes(id) ? s.filter((x) => x !== id) : [...s, id]));

  const close = () => {
    setName('');
    setSelected([]);
    create.reset();
    onClose();
  };

  return (
    <Dialog open={open} onClose={close} fullWidth maxWidth="xs">
      <DialogTitle>Tạo nhóm chat</DialogTitle>
      <DialogContent>
        {create.isError && (
          <Alert severity="error" sx={{ mb: 1 }}>
            {create.error.response?.data?.message ?? 'Không tạo được nhóm chat'}
          </Alert>
        )}
        <TextField fullWidth label="Tên nhóm" margin="dense" value={name}
                   onChange={(e) => setName(e.target.value)} slotProps={{ htmlInput: { maxLength: 150 } }} />
        <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
          Chọn ít nhất 2 người bạn
        </Typography>
        <List dense sx={{ maxHeight: 300, overflowY: 'auto' }}>
          {friends.map((f) => (
            <ListItemButton key={f.id} onClick={() => toggle(f.id)}>
              <Checkbox edge="start" checked={selected.includes(f.id)} tabIndex={-1} disableRipple />
              <ListItemText primary={f.fullName} />
            </ListItemButton>
          ))}
        </List>
      </DialogContent>
      <DialogActions>
        <Button onClick={close}>Hủy</Button>
        <Button variant="contained"
                disabled={!name.trim() || selected.length < 2 || create.isPending}
                onClick={() => create.mutate({ name, memberIds: selected }, { onSuccess: close })}>
          Tạo
        </Button>
      </DialogActions>
    </Dialog>
  );
}
