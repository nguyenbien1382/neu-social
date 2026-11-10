import { Link as RouterLink, useSearchParams } from 'react-router-dom';
import {
  Alert, Avatar, Box, Button, CircularProgress, List, ListItem, ListItemAvatar,
  ListItemButton, ListItemText, Paper, Stack, Tab, Tabs, Typography,
} from '@mui/material';
import { socialApi } from '../api/socialApi';
import { useSocialAction, useUserList } from '../hooks/useSocial';
import { getErrorMessage } from '../utils/errors';

const TABS = [
  { key: 'friends', label: 'Bạn bè', queryKey: ['friends'], fetcher: socialApi.friends,
    empty: 'Bạn chưa có bạn bè nào.', since: 'Bạn bè từ' },
  { key: 'incoming', label: 'Lời mời đã nhận', queryKey: ['friendRequests', 'incoming'], fetcher: socialApi.incoming,
    empty: 'Không có lời mời kết bạn nào.', since: 'Gửi lúc' },
  { key: 'outgoing', label: 'Lời mời đã gửi', queryKey: ['friendRequests', 'outgoing'], fetcher: socialApi.outgoing,
    empty: 'Bạn chưa gửi lời mời nào.', since: 'Gửi lúc' },
  { key: 'blocks', label: 'Đã chặn', queryKey: ['blocks'], fetcher: socialApi.blocks,
    empty: 'Bạn chưa chặn ai.', since: 'Chặn lúc' },
];

export default function FriendsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const current = TABS.find((t) => t.key === searchParams.get('tab')) ?? TABS[0];

  return (
    <Paper sx={{ maxWidth: 800, mx: 'auto', mt: 3 }}>
      <Tabs value={current.key} onChange={(_, v) => setSearchParams({ tab: v })} variant="scrollable">
        {TABS.map((t) => <Tab key={t.key} value={t.key} label={t.label} />)}
      </Tabs>
      <UserList key={current.key} tab={current} />
    </Paper>
  );
}

function UserList({ tab }) {
  const query = useUserList(tab.queryKey, tab.fetcher);

  if (query.isLoading) return <Box sx={{ textAlign: 'center', p: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error" sx={{ m: 2 }}>{getErrorMessage(query.error)}</Alert>;

  const items = query.data.pages.flatMap((p) => p.items);
  if (items.length === 0) {
    return <Typography color="text.secondary" sx={{ p: 3 }}>{tab.empty}</Typography>;
  }

  return (
    <>
      <List>
        {items.map((item) => <UserRow key={item.user.id} item={item} tab={tab} />)}
      </List>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', pb: 2 }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}

function UserRow({ item, tab }) {
  const { user } = item;
  const action = useSocialAction(user.id);

  const button = (label, name, variant = 'outlined') => (
    <Button size="small" variant={variant} disabled={action.isPending} onClick={() => action.mutate(name)}>
      {label}
    </Button>
  );

  return (
    <ListItem
      disablePadding
      secondaryAction={
        <Stack direction="row" spacing={1}>
          {tab.key === 'incoming' && <>{button('Chấp nhận', 'accept', 'contained')}{button('Từ chối', 'reject')}</>}
          {tab.key === 'outgoing' && button('Hủy lời mời', 'cancelRequest')}
          {tab.key === 'blocks' && button('Bỏ chặn', 'unblock')}
        </Stack>
      }
    >
      <ListItemButton component={RouterLink} to={`/users/${user.id}`}>
        <ListItemAvatar>
          <Avatar src={user.avatarUrl ?? undefined}>{user.fullName?.[0]}</Avatar>
        </ListItemAvatar>
        <ListItemText
          primary={user.fullName}
          secondary={item.since && `${tab.since} ${new Date(item.since).toLocaleDateString('vi-VN')}`}
        />
      </ListItemButton>
    </ListItem>
  );
}
