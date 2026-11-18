import { useNavigate } from 'react-router-dom';
import {
  Avatar, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, Tab, Tabs,
} from '@mui/material';
import { Lock, Users } from 'lucide-react';
import { usePeopleList } from '../../hooks/useSocial';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import PickRow from '../ui/PickRow';

const KINDS = {
  friends: { label: 'Bạn bè', empty: 'Chưa có bạn bè nào' },
  followers: { label: 'Người theo dõi', empty: 'Chưa có ai theo dõi' },
  following: { label: 'Đang theo dõi', empty: 'Chưa theo dõi ai' },
  'mutual-friends': { label: 'Bạn chung', empty: 'Không có bạn chung' },
};

/**
 * Someone's friends, followers, following and (on other people's profiles) mutual friends.
 * `kind` is the open tab, or null when the dialog is closed.
 */
export default function PeopleDialog({ userId, name, kind, onKindChange, onClose, showMutual }) {
  if (!kind) return null;
  const kinds = Object.keys(KINDS).filter((k) => showMutual || k !== 'mutual-friends');

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs" scroll="paper">
      <DialogTitle sx={{ pb: 0 }}>{name}</DialogTitle>
      <Tabs value={kind} onChange={(_, v) => onKindChange(v)} variant="scrollable" allowScrollButtonsMobile
            sx={{ px: 1, borderBottom: 1, borderColor: 'divider' }}>
        {kinds.map((k) => <Tab key={k} value={k} label={KINDS[k].label} />)}
      </Tabs>
      <DialogContent sx={{ px: 1.5, py: 1.5, minHeight: 240 }}>
        <PeopleTab key={kind} userId={userId} kind={kind} onOpen={onClose} />
      </DialogContent>
      <DialogActions><Button onClick={onClose}>Đóng</Button></DialogActions>
    </Dialog>
  );
}

function PeopleTab({ userId, kind, onOpen }) {
  const navigate = useNavigate();
  const query = usePeopleList(userId, kind);
  const items = query.data?.pages.flatMap((p) => p.items) ?? [];

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) {
    return query.error?.response?.status === 403
      ? <EmptyState compact icon={Lock} title="Danh sách này đang được giới hạn"
                    description="Người dùng đã giới hạn quyền xem hồ sơ của họ." />
      : <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  }
  if (items.length === 0) return <EmptyState compact icon={Users} title={KINDS[kind].empty} />;

  return (
    <>
      {items.map(({ user }) => (
        <PickRow key={user.id} primary={user.fullName}
                 onClick={() => { onOpen(); navigate(`/users/${user.id}`); }}
                 avatar={<Avatar src={user.avatarUrl ?? undefined} sx={{ width: 38, height: 38 }}>{user.fullName?.[0]}</Avatar>} />
      ))}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', pt: 1 }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
