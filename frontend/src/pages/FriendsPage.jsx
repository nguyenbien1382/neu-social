import { useSearchParams } from 'react-router-dom';
import { Alert, Badge, Box, Button, Paper, Tab, Tabs } from '@mui/material';
import { Ban, Send, UserRoundPlus, Users } from 'lucide-react';
import { socialApi } from '../api/socialApi';
import { useIncomingCount, useSocialAction, useUserList } from '../hooks/useSocial';
import { getErrorMessage } from '../utils/errors';
import PageHeader from '../components/ui/PageHeader';
import UserRow from '../components/ui/UserRow';
import SuggestionsCard from '../components/people/SuggestionsCard';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/States';

const TABS = [
  { key: 'friends', label: 'Bạn bè', queryKey: ['friends'], fetcher: socialApi.friends, icon: Users,
    empty: 'Bạn chưa có bạn bè nào.', hint: 'Tìm bạn học bằng ô tìm kiếm phía trên và gửi lời mời kết bạn.',
    since: 'Bạn bè từ' },
  { key: 'incoming', label: 'Lời mời đã nhận', queryKey: ['friendRequests', 'incoming'], fetcher: socialApi.incoming,
    icon: UserRoundPlus, empty: 'Không có lời mời kết bạn nào.', since: 'Gửi lúc' },
  { key: 'outgoing', label: 'Lời mời đã gửi', queryKey: ['friendRequests', 'outgoing'], fetcher: socialApi.outgoing,
    icon: Send, empty: 'Bạn chưa gửi lời mời nào.', since: 'Gửi lúc' },
  { key: 'blocks', label: 'Đã chặn', queryKey: ['blocks'], fetcher: socialApi.blocks, icon: Ban,
    empty: 'Bạn chưa chặn ai.', since: 'Chặn lúc' },
];

export default function FriendsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const { data: incomingCount = 0 } = useIncomingCount();
  const current = TABS.find((t) => t.key === searchParams.get('tab')) ?? TABS[0];

  return (
    <Box sx={{ maxWidth: 800, mx: 'auto' }}>
      <PageHeader title="Bạn bè" subtitle="Quản lý bạn bè, lời mời kết bạn và danh sách chặn." />
      <Paper sx={{ overflow: 'hidden' }}>
        <Tabs value={current.key} onChange={(_, v) => setSearchParams({ tab: v })} variant="scrollable"
              allowScrollButtonsMobile aria-label="Danh mục bạn bè"
              sx={{ px: { xs: 0.5, sm: 1 }, borderBottom: 1, borderColor: 'divider' }}>
          {TABS.map((t) => (
            <Tab key={t.key} value={t.key}
                 label={t.key === 'incoming' && incomingCount > 0
                   ? <Badge color="error" badgeContent={incomingCount} sx={{ pr: 1.75 }}>{t.label}</Badge>
                   : t.label} />
          ))}
        </Tabs>
        <UserList key={current.key} tab={current} />
      </Paper>
      {current.key === 'friends' && (
        <Box sx={{ mt: 2 }}><SuggestionsCard size={10} title="Gợi ý kết bạn" /></Box>
      )}
    </Box>
  );
}

function UserList({ tab }) {
  const query = useUserList(tab.queryKey, tab.fetcher);

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;

  const items = query.data.pages.flatMap((p) => p.items);
  if (items.length === 0) return <EmptyState icon={tab.icon} title={tab.empty} description={tab.hint} />;

  return (
    <>
      {items.map((item) => <FriendRow key={item.user.id} item={item} tab={tab} />)}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', py: 1.5, borderTop: 1, borderColor: 'divider' }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}

function FriendRow({ item, tab }) {
  const { user } = item;
  const action = useSocialAction(user.id);

  const button = (label, name, variant = 'outlined') => (
    <Button size="small" variant={variant} disabled={action.isPending} onClick={() => action.mutate(name)}>
      {label}
    </Button>
  );

  const actions = {
    incoming: <>{button('Chấp nhận', 'accept', 'contained')}{button('Từ chối', 'reject')}</>,
    outgoing: button('Hủy lời mời', 'cancelRequest'),
    blocks: button('Bỏ chặn', 'unblock'),
  }[tab.key];

  return (
    <>
      <UserRow user={user} actions={actions}
               secondary={item.since && `${tab.since} ${new Date(item.since).toLocaleDateString('vi-VN')}`} />
      {action.isError && <Alert severity="error" sx={{ mx: 2, mb: 1 }}>{getErrorMessage(action.error)}</Alert>}
    </>
  );
}
