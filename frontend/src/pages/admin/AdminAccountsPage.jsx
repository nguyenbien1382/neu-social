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
  lock: { title: 'Khóa tài khoản', required: true },
  suspend: { title: 'Tạm khóa tài khoản', required: true, days: true },
  unlock: { title: 'Mở khóa tài khoản', required: false },
  warn: { title: 'Cảnh cáo người dùng', required: true },
};

const until = (value) =>
  new Date(value).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: 'numeric' });

/** A suspended account is LOCKED with a lockedUntil date */
function StatusChip({ account }) {
  if (account.status === 'LOCKED' && account.lockedUntil) {
    return <Chip size="small" color="warning" label={`Tạm khóa đến ${until(account.lockedUntil)}`} />;
  }
  return (
    <Chip size="small" label={STATE_LABEL[account.status] ?? account.status}
          color={account.status === 'LOCKED' ? 'error' : account.status === 'ACTIVE' ? 'success' : 'default'} />
  );
}

export default function AdminAccountsPage() {
  const captionId = useId();
  const [text, setText] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [pending, setPending] = useState(null);          // { id, action }
  const q = useDebounce(text.trim(), 300);

  const params = { ...(q && { q }), ...(status && { status }) };
  const { data } = useAdminList('accounts', params, page);
  const moderate = useModerate();

  const run = (note, extra) => {
    moderate.mutate({ target: 'accounts', id: pending.id, action: pending.action, note, ...extra });
    setPending(null);
  };

  return (
    <>
      <PageHeader title="Tài khoản" subtitle="Tìm kiếm, cảnh cáo, tạm khóa, khóa và mở khóa tài khoản người dùng." />
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', mb: 2 }}>
        <TextField size="small" label="Tên, email hoặc mã sinh viên" value={text} sx={{ width: 320, maxWidth: '100%' }}
                   onChange={(e) => { setText(e.target.value); setPage(0); }} />
        <TextField select size="small" label="Trạng thái" value={status} sx={{ minWidth: 180 }}
                   onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
          <MenuItem value="">Tất cả</MenuItem>
          {/* Deleted accounts only show up when asked for */}
          {['ACTIVE', 'LOCKED', 'INACTIVE', 'DELETED'].map((s) => <MenuItem key={s} value={s}>{STATE_LABEL[s]}</MenuItem>)}
        </TextField>
      </Stack>

      {moderate.isError && <Alert severity="error" sx={{ mb: 2 }}>{getErrorMessage(moderate.error)}</Alert>}

      <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
        <Table sx={{ minWidth: 720 }}>
          <caption id={captionId} className="visually-hidden">Danh sách tài khoản người dùng</caption>
          <TableHead>
            <TableRow>
              <TableCell>Họ tên</TableCell><TableCell>Email</TableCell><TableCell>Mã SV</TableCell>
              <TableCell>Trạng thái</TableCell><TableCell>Ngày tạo</TableCell><TableCell align="right" />
            </TableRow>
          </TableHead>
          <TableBody>
            {(data?.items ?? []).map((a) => (
              <TableRow key={a.id}>
                <TableCell>
                  <Link href={`/users/${a.id}`} target="_blank" rel="noreferrer">{a.fullName}</Link>
                </TableCell>
                <TableCell>{a.email}</TableCell>
                <TableCell>{a.studentCode ?? ''}</TableCell>
                <TableCell><StatusChip account={a} /></TableCell>
                <TableCell>{new Date(a.createdAt).toLocaleDateString('vi-VN')}</TableCell>
                <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                  {a.status === 'ACTIVE' && (
                    <>
                      <Button size="small" onClick={() => setPending({ id: a.id, action: 'warn' })}>Cảnh cáo</Button>
                      <Button size="small" color="warning" onClick={() => setPending({ id: a.id, action: 'suspend' })}>
                        Tạm khóa
                      </Button>
                      <Button size="small" color="error" onClick={() => setPending({ id: a.id, action: 'lock' })}>Khóa</Button>
                    </>
                  )}
                  {a.status === 'LOCKED' && (
                    <Button size="small" onClick={() => setPending({ id: a.id, action: 'unlock' })}>Mở khóa</Button>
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
