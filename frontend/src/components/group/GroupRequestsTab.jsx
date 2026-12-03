import { Alert, Box, Button } from '@mui/material';
import { UserRoundCheck } from 'lucide-react';
import { useGroupAction, useGroupRequests } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import UserRow from '../ui/UserRow';

export default function GroupRequestsTab({ group }) {
  const query = useGroupRequests(group.id);
  const action = useGroupAction(group.id);

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  const requests = query.data.pages.flatMap((p) => p.items);
  if (requests.length === 0) {
    return <EmptyState compact icon={UserRoundCheck} title="Không có yêu cầu nào"
                       description="Yêu cầu tham gia nhóm mới sẽ xuất hiện ở đây." />;
  }

  return (
    <>
      {action.isError && <Alert severity="error" sx={{ m: 2, mb: 0 }}>{getErrorMessage(action.error)}</Alert>}
      {requests.map(({ user, since }) => (
        <UserRow key={user.id} user={user}
                 secondary={`Gửi yêu cầu ${new Date(since).toLocaleDateString('vi-VN')}`}
                 actions={(
                   <>
                     <Button size="small" variant="contained" disabled={action.isPending}
                             onClick={() => action.mutate({ action: 'approve', accountId: user.id })}>Duyệt</Button>
                     <Button size="small" variant="outlined" disabled={action.isPending}
                             onClick={() => action.mutate({ action: 'reject', accountId: user.id })}>Từ chối</Button>
                   </>
                 )} />
      ))}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', py: 2 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
