import { useState } from 'react';
import {
  Alert, Avatar, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, Stack, Typography,
} from '@mui/material';
import { Camera, UserRoundPlus } from 'lucide-react';
import { useAllFriends } from '../../hooks/useSocial';
import { useChatAction, useChatMembers } from '../../hooks/useChat';
import { useAuth } from '../../context/AuthContext';
import { fileApi } from '../../api/fileApi';
import { shrinkImage } from '../../utils/image';
import { getErrorMessage } from '../../utils/errors';
import PickRow from '../ui/PickRow';
import ChatAvatar from './ChatAvatar';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const MAX_IMAGE = 5 * 1024 * 1024;

const personAvatar = (user) => (
  <Avatar src={user.avatarUrl || undefined} sx={{ width: 38, height: 38 }}>{user.fullName?.[0]}</Avatar>
);

function SectionTitle({ children }) {
  return (
    <Typography variant="overline" color="text.secondary" component="h3" sx={{ display: 'block', px: 1, mt: 2, mb: 0.5 }}>
      {children}
    </Typography>
  );
}

export default function ChatMembersDialog({ open, onClose, conversation }) {
  const { user } = useAuth();
  const isAdmin = conversation.myRole === 'ADMIN';
  const { data: members = [] } = useChatMembers(conversation.id, open);
  const { data: friends = [] } = useAllFriends(open && isAdmin);
  const action = useChatAction(conversation.id);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [avatarError, setAvatarError] = useState('');
  const [memberError, setMemberError] = useState('');

  const handleClose = () => {
    if (avatarBusy || action.isPending) return;
    setAvatarError('');
    setMemberError('');
    onClose();
  };

  // Admins can set a group picture, or remove it to go back to the members' avatars
  const pickAvatar = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!IMAGE_TYPES.includes(file.type)) return setAvatarError('Chỉ chấp nhận ảnh JPG, PNG, GIF hoặc WEBP');
    setAvatarError('');
    setAvatarBusy(true);
    try {
      const small = await shrinkImage(file, 512);
      if (small.size > MAX_IMAGE) {
        setAvatarError('Ảnh tối đa 5 MB');
        return;
      }
      const uploaded = await fileApi.upload(small);
      await action.mutateAsync({ action: 'changeAvatar', avatarFileId: uploaded.id });
    } catch (err) {
      setAvatarError(getErrorMessage(err));
    } finally {
      setAvatarBusy(false);
    }
  };
  const removeAvatar = () => {
    setAvatarError('');
    action.mutate({ action: 'changeAvatar', avatarFileId: null },
                  { onError: (err) => setAvatarError(getErrorMessage(err)) });
  };

  const memberIds = new Set(members.map((m) => m.user.id));
  const candidates = friends.filter((f) => !memberIds.has(f.id));

  return (
    <Dialog open={open} onClose={handleClose} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle>Thành viên ({members.length})</DialogTitle>
      <DialogContent dividers sx={{ px: 1.5, pt: 1.5 }}>
        {memberError && <Alert severity="error" onClose={() => setMemberError('')} sx={{ mb: 1 }}>{memberError}</Alert>}
        {isAdmin && (
          <>
            <Stack direction="row" spacing={2} useFlexGap
                   sx={{ alignItems: 'center', flexWrap: 'wrap', p: 1.5, borderRadius: 3, bgcolor: 'surface.muted' }}>
              <ChatAvatar conversation={conversation} size={56} />
              <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
                <Button size="small" variant="outlined" component="label" disabled={avatarBusy}
                        startIcon={<Camera size={15} />}>
                  {avatarBusy ? 'Đang tải...' : 'Đổi ảnh nhóm'}
                  <input hidden type="file" accept={IMAGE_TYPES.join(',')} disabled={avatarBusy} onChange={pickAvatar} />
                </Button>
                {conversation.avatarUrl && (
                  <Button size="small" disabled={avatarBusy || action.isPending} onClick={removeAvatar}>
                    Dùng ảnh thành viên
                  </Button>
                )}
              </Stack>
            </Stack>
            {avatarError && <Alert severity="error" sx={{ mt: 1 }}>{avatarError}</Alert>}
          </>
        )}

        <SectionTitle>Trong nhóm</SectionTitle>
        {members.map((m) => (
          <PickRow key={m.user.id} avatar={personAvatar(m.user)}
                   primary={m.user.id === user?.id ? `${m.user.fullName} (bạn)` : m.user.fullName}
                   secondary={m.role === 'ADMIN' ? 'Quản trị viên' : null}
                   action={isAdmin && m.user.id !== user?.id && (
                     <Button size="small" color="error" disabled={action.isPending}
                             onClick={() => {
                               setMemberError('');
                               action.mutate(
                                 { action: 'removeMember', accountId: m.user.id },
                                 { onError: (err) => setMemberError(getErrorMessage(err)) },
                               );
                             }}>
                       Xóa
                     </Button>
                   )} />
        ))}

        {isAdmin && candidates.length > 0 && (
          <>
            <SectionTitle>Thêm bạn bè</SectionTitle>
            {candidates.map((f) => (
              <PickRow key={f.id} avatar={personAvatar(f)} primary={f.fullName}
                       action={(
                         <Button size="small" variant="outlined" startIcon={<UserRoundPlus size={15} />}
                                 disabled={action.isPending}
                                 onClick={() => {
                                   setMemberError('');
                                   action.mutate(
                                     { action: 'addMembers', memberIds: [f.id] },
                                     { onError: (err) => setMemberError(getErrorMessage(err)) },
                                   );
                                 }}>
                           Thêm
                         </Button>
                       )} />
            ))}
          </>
        )}
        {isAdmin && candidates.length === 0 && friends.length > 0 && (
          <Box sx={{ px: 1, mt: 2 }}>
            <Chip size="small" label="Tất cả bạn bè của bạn đã ở trong nhóm" />
          </Box>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={handleClose} disabled={avatarBusy || action.isPending}>Đóng</Button>
      </DialogActions>
    </Dialog>
  );
}
