import { useState } from 'react';
import {
  Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, TextField,
} from '@mui/material';
import { Send } from 'lucide-react';
import { useSharePost } from '../../hooks/useInteractions';
import { useUpdatePost } from '../../hooks/usePosts';
import { useAllMyGroups } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import { POST_VISIBILITY } from '../../utils/format';
import { useMentionText } from '../../hooks/useMentionText';
import MentionField from '../ui/MentionField';
import SharedPostEmbed from './SharedPostEmbed';
import SendPostToChatDialog from '../chat/SendPostToChatDialog';

/** Pass `original` to share it, or `share` (an existing SHARE post) to edit it. */
export default function ShareDialog({ open, onClose, original, share }) {
  if (!open) return null;
  return <ShareBody onClose={onClose} original={original ?? share?.originalPost} share={share} />;
}

function ShareBody({ onClose, original, share }) {
  const isEdit = Boolean(share);
  const text = useMentionText(share?.content ?? '');
  const [visibility, setVisibility] = useState(share?.visibility ?? 'PUBLIC');
  const [target, setTarget] = useState('PROFILE');                  // 'PROFILE' or a group id
  const [error, setError] = useState('');
  const [sendingToChat, setSendingToChat] = useState(false);
  const { data: myGroups = [] } = useAllMyGroups(!isEdit);
  const inGroup = target !== 'PROFILE' || Boolean(share?.group);
  const sharePost = useSharePost();
  const updatePost = useUpdatePost();
  const busy = sharePost.isPending || updatePost.isPending;

  const handleSubmit = async () => {
    setError('');
    try {
      const content = text.markup();
      if (isEdit) {
        await updatePost.mutateAsync({
          id: share.id,
          // anonymous is always sent: the backend rejects a body without its boolean fields
          body: {
            postType: 'SHARE', content, visibility, courseId: null, tagIds: [], fileIds: [],
            anonymous: share.anonymous ?? false,
          },
        });
      } else {
        await sharePost.mutateAsync({
          postId: original.id,
          body: { content, visibility, groupId: target === 'PROFILE' ? null : target, anonymous: false },
        });
      }
      onClose();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  return (
    <Dialog open onClose={busy ? undefined : onClose} fullWidth maxWidth="sm">
      <DialogTitle>{isEdit ? 'Chỉnh sửa bài chia sẻ' : 'Chia sẻ bài viết'}</DialogTitle>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        {/* UC08 step 2: where to share. Phase 6 adds the user's groups, Phase 7 "Gửi qua tin nhắn" */}
        <TextField select fullWidth size="small" label="Chia sẻ lên" sx={{ mb: 2 }} disabled={isEdit}
                   value={isEdit ? (share.group ? share.group.id : 'PROFILE') : target}
                   onChange={(e) => setTarget(e.target.value)}>
          <MenuItem value="PROFILE">Trang cá nhân của bạn</MenuItem>
          {isEdit && share.group && <MenuItem value={share.group.id}>Nhóm: {share.group.name}</MenuItem>}
          {!isEdit && myGroups.map((g) => <MenuItem key={g.id} value={g.id}>Nhóm: {g.name}</MenuItem>)}
        </TextField>

        <MentionField mention={text} fullWidth multiline minRows={2} autoFocus
                      placeholder="Hãy nói gì đó về nội dung này..."
                      slotProps={{ htmlInput: { maxLength: 2000 } }} />

        <Box sx={{ mt: 2, mx: -2 }}>
          <SharedPostEmbed original={original} />
        </Box>

        {!inGroup && (
          <TextField select fullWidth size="small" label="Ai có thể xem" sx={{ mt: 2 }}
                     value={visibility} onChange={(e) => setVisibility(e.target.value)}>
            {Object.entries(POST_VISIBILITY).map(([value, label]) => (
              <MenuItem key={value} value={value}>{label}</MenuItem>
            ))}
          </TextField>
        )}
      </DialogContent>
      {/* Wraps on phones: "Gửi qua tin nhắn" on its own line, the two main buttons under it */}
      <DialogActions sx={{ flexWrap: 'wrap', rowGap: 1 }}>
        {/* UC08 flow 3.2: send the post in a chat instead of sharing it as a post */}
        {!isEdit && original && (
          <Button onClick={() => setSendingToChat(true)} disabled={busy} startIcon={<Send size={16} />}
                  sx={{ mr: 'auto' }}>
            Gửi qua tin nhắn
          </Button>
        )}
        <Button onClick={onClose} disabled={busy}>Hủy</Button>
        <Button variant="contained" onClick={handleSubmit} disabled={busy || (!isEdit && !original)}>
          {busy ? 'Đang xử lý...' : isEdit ? 'Lưu' : 'Chia sẻ ngay'}
        </Button>
      </DialogActions>
      {original && (
        <SendPostToChatDialog open={sendingToChat} onClose={() => setSendingToChat(false)} postId={original.id} />
      )}
    </Dialog>
  );
}
