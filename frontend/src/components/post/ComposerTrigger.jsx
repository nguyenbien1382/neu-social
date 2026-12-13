import { lazy, useState } from 'react';
import { Avatar, Button, ButtonBase, Paper, Stack } from '@mui/material';
import { SquarePen } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import LoadOnOpen from '../ui/LoadOnOpen';

const PostComposerDialog = lazy(() => import('./PostComposerDialog'));

// Start downloading the composer as soon as the pointer comes near it, so it opens without a wait
const preloadComposer = () => import('./PostComposerDialog');

export default function ComposerTrigger({ groupId }) {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const firstName = user?.fullName?.trim().split(' ').pop();

  return (
    <Paper sx={{ p: { xs: 1.5, sm: 2 } }} onPointerEnter={preloadComposer} onFocus={preloadComposer}>
      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
        <Avatar src={user?.avatarUrl ?? undefined} sx={{ width: 42, height: 42 }}>{user?.fullName?.[0]}</Avatar>
        {/* Looks like an input, behaves like a button (reachable and openable from the keyboard) */}
        <ButtonBase onClick={() => setOpen(true)} aria-label="Tạo bài viết"
                    sx={{ flex: 1, minWidth: 0, justifyContent: 'flex-start', height: 44, px: 2,
                          borderRadius: 22, bgcolor: 'surface.muted', border: 1, borderColor: 'divider',
                          color: 'text.secondary', fontSize: '0.9375rem', textAlign: 'left',
                          transition: 'background-color 160ms, border-color 160ms',
                          '&:hover': { bgcolor: 'surface.sage', borderColor: 'transparent' } }}>
          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
            {firstName ? `${firstName}, bạn đang nghĩ gì?` : 'Bạn đang nghĩ gì?'}
          </span>
        </ButtonBase>
        <Button variant="contained" startIcon={<SquarePen size={17} />} onClick={() => setOpen(true)}
                sx={{ display: { xs: 'none', sm: 'inline-flex' }, flexShrink: 0 }}>
          Đăng bài
        </Button>
      </Stack>

      <LoadOnOpen open={open}>
        <PostComposerDialog open={open} groupId={groupId} onClose={() => setOpen(false)} />
      </LoadOnOpen>
    </Paper>
  );
}
