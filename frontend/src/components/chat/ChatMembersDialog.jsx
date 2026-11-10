import { useState } from 'react';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, Divider,
  List, ListItem, ListItemText, Stack, Typography,
} from '@mui/material';
import { useAllFriends } from '../../hooks/useSocial';
import { useChatAction, useChatMembers } from '../../hooks/useChat';
import { useAuth } from '../../context/AuthContext';
import { fileApi } from '../../api/fileApi';
import { shrinkImage } from '../../utils/image';
import { getErrorMessage } from '../../utils/errors';
import ChatAvatar from './ChatAvatar';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];

export default function ChatMembersDialog({ open, onClose, conversation }) {
  const { user } = useAuth();
  const isAdmin = conversation.myRole === 'ADMIN';
  const { data: members = [] } = useChatMembers(conversation.id, open);
  const { data: friends = [] } = useAllFriends(open && isAdmin);
  const action = useChatAction(conversation.id);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [avatarError, setAvatarError] = useState('');

  // Admins can set a group picture, or remove it to go back to the members' avatars
  const pickAvatar = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!IMAGE_TYPES.includes(file.type)) return setAvatarError('Chỉ chấp nhận ảnh JPG, PNG, GIF hoặc WEBP');
    setAvatarError('');
    setAvatarBusy(true);
    try {
      const uploaded = await fileApi.upload(await shrinkImage(file, 512));
      await action.mutateAsync({ action: 'changeAvatar', avatarFileId: uploaded.id });
    } catch (err) {
      setAvatarError(getErrorMessage(err));
    } finally {
      setAvatarBusy(false);
    }
  };
  const removeAvatar = () =>
    action.mutate({ action: 'changeAvatar', avatarFileId: null },
                  { onError: (err) => setAvatarError(getErrorMessage(err)) });

  const memberIds = new Set(members.map((m) => m.user.id));
  const candidates = friends.filter((f) => !memberIds.has(f.id));

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Thành viên ({members.length})</DialogTitle>
      <DialogContent>
        {isAdmin && (
          <>
            <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
              <ChatAvatar conversation={conversation} size={56} />
              <Button size="small" variant="outlined" component="label" disabled={avatarBusy}>
                {avatarBusy ? 'Đang tải...' : 'Đổi ảnh nhóm'}
                <input hidden type="file" accept={IMAGE_TYPES.join(',')} onChange={pickAvatar} />
              </Button>
              {conversation.avatarUrl && (
                <Button size="small" disabled={avatarBusy || action.isPending} onClick={removeAvatar}>
                  Dùng ảnh thành viên
                </Button>
              )}
            </Stack>
            {avatarError && <Alert severity="error" sx={{ mb: 1 }}>{avatarError}</Alert>}
            <Divider sx={{ mb: 1 }} />
          </>
        )}
        <List dense>
          {members.map((m) => (
            <ListItem key={m.user.id}
                      secondaryAction={isAdmin && m.user.id !== user.id && (
                        <Button size="small" color="error"
                                onClick={() => action.mutate({ action: 'removeMember', accountId: m.user.id })}>
                          Xóa
                        </Button>
                      )}>
              <ListItemText primary={m.user.fullName}
                            secondary={m.role === 'ADMIN' ? 'Quản trị viên' : null} />
            </ListItem>
          ))}
        </List>

        {isAdmin && candidates.length > 0 && (
          <>
            <Divider sx={{ my: 1 }} />
            <Typography variant="subtitle2">Thêm bạn bè</Typography>
            <List dense>
              {candidates.map((f) => (
                <ListItem key={f.id}
                          secondaryAction={
                            <Button size="small"
                                    onClick={() => action.mutate({ action: 'addMembers', memberIds: [f.id] })}>
                              Thêm
                            </Button>
                          }>
                  <ListItemText primary={f.fullName} />
                </ListItem>
              ))}
            </List>
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Đóng</Button>
      </DialogActions>
    </Dialog>
  );
}
