import { useId, useState } from 'react';
import {
  Alert, Box, Button, Chip, Link, MenuItem, Pagination, Paper, Stack, Table, TableBody, TableCell,
  TableHead, TableRow, TextField,
} from '@mui/material';
import { useAdminList, useModerate } from '../../hooks/useAdmin';
import { useDebounce } from '../../hooks/useDebounce';
import { getErrorMessage } from '../../utils/errors';
import { STATE_LABEL } from '../../utils/adminLabels';
import NoteDialog from '../../components/admin/NoteDialog';
import PageHeader from '../../components/ui/PageHeader';
import { ErrorState, LoadingState } from '../../components/ui/States';

const ACTIONS = {
  lock: { title: 'Khóa nhóm', required: true },
  unlock: { title: 'Mở khóa nhóm', required: false },
};

export default function AdminGroupsPage() {
  const captionId = useId();
  const [text, setText] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [pending, setPending] = useState(null);          // { id, action }
  const q = useDebounce(text.trim(), 300);

  const params = { ...(q && { q }), ...(status && { status }) };
  const { data, isLoading, isError, error, refetch } = useAdminList('groups', params, page);
  const moderate = useModerate();
  const totalPages = data ? Math.max(1, Math.ceil(data.totalElements / data.size)) : 1;

  const run = (note) => {
    const req = pending;
    moderate.mutate(
      { target: 'groups', id: req.id, action: req.action, note },
      {
        onSuccess: () => {
          setPending(null);
          if ((data?.items.length ?? 0) <= 1 && page > 0 && status) setPage((p) => Math.max(0, p - 1));
        },
        onError: () => setPending(null),
      },
    );
  };

  return (
    <>
      <PageHeader title="Nhóm học tập" subtitle="Khóa hoặc mở khóa các nhóm vi phạm quy định." />
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', mb: 2 }}>
        <TextField size="small" label="Tên nhóm" value={text} sx={{ width: 320, maxWidth: '100%' }}
                   onChange={(e) => { setText(e.target.value); setPage(0); }} />
        <TextField select size="small" label="Trạng thái" value={status} sx={{ minWidth: 180 }}
                   onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
          <MenuItem value="">Tất cả</MenuItem>
          {['ACTIVE', 'LOCKED'].map((s) => <MenuItem key={s} value={s}>{STATE_LABEL[s]}</MenuItem>)}
        </TextField>
      </Stack>

      {moderate.isError && <Alert severity="error" sx={{ mb: 2 }}>{getErrorMessage(moderate.error)}</Alert>}
      {isError && <Paper sx={{ mb: 2 }}><ErrorState compact error={error} onRetry={refetch} /></Paper>}

      {isLoading ? <LoadingState /> : (
      <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
        <Table sx={{ minWidth: 720 }}>
          <caption id={captionId} className="visually-hidden">Danh sách nhóm học tập</caption>
          <TableHead>
            <TableRow>
              <TableCell>Tên nhóm</TableCell><TableCell>Quyền riêng tư</TableCell>
              <TableCell>Trạng thái</TableCell><TableCell>Ngày tạo</TableCell><TableCell align="right" />
            </TableRow>
          </TableHead>
          <TableBody>
            {(data?.items ?? []).map((g) => (
              <TableRow key={g.id}>
                <TableCell>
                  <Link href={`/groups/${g.id}`} target="_blank" rel="noreferrer">{g.name}</Link>
                </TableCell>
                <TableCell>{g.privacy === 'PUBLIC' ? 'Công khai' : 'Riêng tư'}</TableCell>
                <TableCell>
                  <Chip size="small" label={STATE_LABEL[g.status]}
                        color={g.status === 'LOCKED' ? 'error' : g.status === 'ACTIVE' ? 'success' : 'default'} />
                </TableCell>
                <TableCell>{new Date(g.createdAt).toLocaleDateString('vi-VN')}</TableCell>
                <TableCell align="right">
                  {g.status === 'ACTIVE' && (
                    <Button size="small" color="error" disabled={moderate.isPending} onClick={() => setPending({ id: g.id, action: 'lock' })}>Khóa</Button>
                  )}
                  {g.status === 'LOCKED' && (
                    <Button size="small" disabled={moderate.isPending} onClick={() => setPending({ id: g.id, action: 'unlock' })}>Mở khóa</Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
            {data && data.items.length === 0 && (
              <TableRow>
                <TableCell colSpan={5} align="center" sx={{ py: 4, color: 'text.secondary' }}>
                  Không có nhóm học tập nào phù hợp.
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

      <NoteDialog request={pending && ACTIONS[pending.action]} busy={moderate.isPending}
                  onClose={() => setPending(null)} onSubmit={run} />
    </>
  );
}
