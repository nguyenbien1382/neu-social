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
  const { data } = useAdminList('groups', params, page);
  const moderate = useModerate();

  const run = (note) => {
    moderate.mutate({ target: 'groups', id: pending.id, action: pending.action, note });
    setPending(null);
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
                    <Button size="small" color="error" onClick={() => setPending({ id: g.id, action: 'lock' })}>Khóa</Button>
                  )}
                  {g.status === 'LOCKED' && (
                    <Button size="small" onClick={() => setPending({ id: g.id, action: 'unlock' })}>Mở khóa</Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Paper>

      {data && data.totalElements > data.size && (
        <Box display="flex" justifyContent="center" mt={2}>
          <Pagination page={page + 1} count={Math.ceil(data.totalElements / data.size)}
                      onChange={(_, value) => setPage(value - 1)} />
        </Box>
      )}

      <NoteDialog request={pending && ACTIONS[pending.action]} onClose={() => setPending(null)} onSubmit={run} />
    </>
  );
}
