import { useId, useState } from 'react';
import {
  Alert, Box, Button, Link, Pagination, Paper, Table, TableBody, TableCell, TableHead, TableRow,
} from '@mui/material';
import { useAdminList, useModerate } from '../../hooks/useAdmin';
import { getErrorMessage } from '../../utils/errors';
import { ACTION_LABEL, TARGET_LABEL, targetLink } from '../../utils/adminLabels';
import PageHeader from '../../components/ui/PageHeader';
import ConfirmDialog from '../../components/ui/ConfirmDialog';
import { ErrorState, LoadingState } from '../../components/ui/States';

// Actions that can be reversed, and the call that reverses them
const UNDO = {
  LOCK_ACCOUNT: ['accounts', 'unlock'],
  SUSPEND_ACCOUNT: ['accounts', 'unlock'],
  HIDE_POST: ['posts', 'unhide'],
  HIDE_COMMENT: ['comments', 'unhide'],
  HIDE_MESSAGE: ['messages', 'unhide'],
  LOCK_GROUP: ['groups', 'unlock'],
};

export default function AdminLogsPage() {
  const captionId = useId();
  const [page, setPage] = useState(0);
  const [undoing, setUndoing] = useState(null);
  const [notice, setNotice] = useState('');
  const { data, isLoading, isError, error, refetch } = useAdminList('logs', {}, page);
  const moderate = useModerate();
  const totalPages = data ? Math.max(1, Math.ceil(data.totalElements / data.size)) : 1;

  const confirmUndo = () => {
    if (!undoing) return;
    const [target, action] = UNDO[undoing.action];
    const log = undoing;
    setNotice('');
    moderate.mutate(
      { target, id: log.targetId, action, note: `Hoàn tác thao tác #${log.id}` },
      {
        onSuccess: () => {
          setUndoing(null);
          setNotice(`Đã hoàn tác thao tác #${log.id}.`);
        },
        onError: () => setUndoing(null),
      },
    );
  };

  return (
    <>
      <PageHeader title="Nhật ký quản trị" subtitle="Mọi thao tác của quản trị viên, mới nhất ở trên. Có thể hoàn tác thao tác khóa và ẩn." />
      {notice && <Alert severity="success" onClose={() => setNotice('')} sx={{ mb: 2 }}>{notice}</Alert>}
      {moderate.isError && <Alert severity="error" sx={{ mb: 2 }}>{getErrorMessage(moderate.error)}</Alert>}
      {isError && <Paper sx={{ mb: 2 }}><ErrorState compact error={error} onRetry={refetch} /></Paper>}

      {isLoading ? <LoadingState /> : (
      <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
        <Table sx={{ minWidth: 720 }}>
          <caption id={captionId} className="visually-hidden">Nhật ký thao tác quản trị</caption>
          <TableHead>
            <TableRow>
              <TableCell>Thời gian</TableCell><TableCell>Quản trị viên</TableCell>
              <TableCell>Thao tác</TableCell><TableCell>Đối tượng</TableCell>
              <TableCell>Báo cáo</TableCell><TableCell>Ghi chú</TableCell><TableCell align="right" />
            </TableRow>
          </TableHead>
          <TableBody>
            {(data?.items ?? []).map((log) => {
              // A comment has no page of its own, so only link the other types (targetLink skips messages too)
              const link = log.targetType === 'COMMENT' ? null : targetLink(log.targetType, log.targetId);
              const label = `${TARGET_LABEL[log.targetType] ?? log.targetType} #${log.targetId}`;
              return (
                <TableRow key={log.id}>
                  <TableCell>{new Date(log.createdAt).toLocaleString('vi-VN')}</TableCell>
                  <TableCell>{log.admin?.fullName ?? ''}</TableCell>
                  <TableCell>{ACTION_LABEL[log.action]}</TableCell>
                  <TableCell>
                    {link ? <Link href={link} target="_blank" rel="noreferrer">{label}</Link> : label}
                  </TableCell>
                  <TableCell>{log.reportId ? `#${log.reportId}` : ''}</TableCell>
                  <TableCell sx={{ maxWidth: 260, overflowWrap: 'break-word' }}>{log.note ?? ''}</TableCell>
                  <TableCell align="right">
                    {UNDO[log.action] && (
                      <Button size="small" disabled={moderate.isPending} onClick={() => setUndoing(log)}>Hoàn tác</Button>
                    )}
                  </TableCell>
                </TableRow>
              );
            })}
            {data && data.items.length === 0 && (
              <TableRow>
                <TableCell colSpan={7} align="center" sx={{ py: 4, color: 'text.secondary' }}>
                  Chưa có nhật ký nào.
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
      </Paper>
      )}

      {data && (data.totalElements > data.size || page > 0) && (
        <Box display="flex" justifyContent="center" mt={2}>
          <Pagination page={Math.min(page + 1, totalPages)} count={totalPages}
                      onChange={(_, value) => setPage(value - 1)} />
        </Box>
      )}

      <ConfirmDialog open={Boolean(undoing)} busy={moderate.isPending}
                     title="Hoàn tác thao tác?"
                     text={undoing && `Hoàn tác "${ACTION_LABEL[undoing.action]}" trên ${TARGET_LABEL[undoing.targetType] ?? undoing.targetType} #${undoing.targetId}?`}
                     confirmLabel="Hoàn tác" onClose={() => setUndoing(null)} onConfirm={confirmUndo} />
    </>
  );
}
