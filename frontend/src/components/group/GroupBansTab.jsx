import { Alert, Box, Button } from '@mui/material';
import { ShieldCheck } from 'lucide-react';
import { useGroupAction, useGroupBans } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import UserRow from '../ui/UserRow';

/** People banned from the group (moderators only). Unbanning lets them ask to join again. */
export default function GroupBansTab({ group }) {
  const query = useGroupBans(group.id);
  const action = useGroupAction(group.id);

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  const items = query.data.pages.flatMap((p) => p.items);
  if (items.length === 0) {
    return <EmptyState compact icon={ShieldCheck} title="Chưa cấm ai"
                       description="Khi xóa một thành viên, bạn có thể chọn cấm họ tham gia lại. Họ sẽ xuất hiện ở đây." />;
  }

  return (
    <>
      {action.isError && <Alert severity="error" sx={{ m: 2, mb: 0 }}>{getErrorMessage(action.error)}</Alert>}
      {items.map((item) => (
        <UserRow key={item.user.id} user={item.user}
                 secondary={item.since && `Bị cấm từ ${new Date(item.since).toLocaleDateString('vi-VN')}`}
                 actions={(
                   <Button size="small" variant="outlined" disabled={action.isPending}
                           onClick={() => action.mutate({ action: 'unban', accountId: item.user.id })}>
                     Bỏ cấm
                   </Button>
                 )} />
      ))}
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
