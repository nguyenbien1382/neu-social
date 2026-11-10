import { useState } from 'react';
import { Avatar, Box, Button, Paper, Stack } from '@mui/material';
import { useAuth } from '../../context/AuthContext';
import PostComposerDialog from './PostComposerDialog';

export default function ComposerTrigger({ groupId }) {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const firstName = user.fullName?.trim().split(' ').pop();

  return (
    <Paper sx={{ p: 2 }}>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
        <Avatar src={user.avatarUrl ?? undefined}>{user.fullName?.[0]}</Avatar>
        <Box onClick={() => setOpen(true)}
             sx={{ flexGrow: 1, px: 2, py: 1.2, borderRadius: 5, bgcolor: 'action.hover',
                   color: 'text.secondary', cursor: 'pointer' }}>
          {firstName}, bạn đang nghĩ gì?
        </Box>
      </Stack>
      <Stack direction="row" sx={{ justifyContent: 'flex-end', mt: 1 }}>
        <Button size="small" onClick={() => setOpen(true)}>Tạo bài viết</Button>
      </Stack>

      <PostComposerDialog open={open} groupId={groupId} onClose={() => setOpen(false)} />
    </Paper>
  );
}
