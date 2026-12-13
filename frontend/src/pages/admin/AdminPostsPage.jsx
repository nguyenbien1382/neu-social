import { useId, useState } from 'react';
import {
  Alert, Box, Button, Chip, Link, MenuItem, Pagination, Paper, Stack, Table, TableBody, TableCell,
  TableHead, TableRow, TextField, Typography,
} from '@mui/material';
import { useAdminList, useModerate } from '../../hooks/useAdmin';
import { useDebounce } from '../../hooks/useDebounce';
import { getErrorMessage } from '../../utils/errors';
import { STATE_LABEL } from '../../utils/adminLabels';
import { stripMarkup } from '../../utils/richText';
import NoteDialog from '../../components/admin/NoteDialog';
import PageHeader from '../../components/ui/PageHeader';
import { ErrorState, LoadingState } from '../../components/ui/States';

const ACTIONS = {
  hide: { title: 'Ẩn bài viết', required: true },
  unhide: { title: 'Bỏ ẩn bài viết', required: false },
};

const REPORTED = [['', 'Tất cả'], ['true', 'Có báo cáo chờ xử lý'], ['false', 'Không có báo cáo']];

export default function AdminPostsPage() {
  const captionId = useId();
  const [text, setText] = useState('');
  const [authorText, setAuthorText] = useState('');
  const [status, setStatus] = useState('');
  const [reported, setReported] = useState('');
  const [page, setPage] = useState(0);
  const [pending, setPending] = useState(null);          // { id, action }
  const q = useDebounce(text.trim(), 300);
  const author = useDebounce(authorText.trim(), 300);

  const params = { ...(q && { q }), ...(author && { author }), ...(status && { status }),
                   ...(reported && { reported }) };
  const { data, isLoading, isError, error, refetch } = useAdminList('posts', params, page);
  const moderate = useModerate();
  const totalPages = data ? Math.max(1, Math.ceil(data.totalElements / data.size)) : 1;

  const run = (note) => {
    const req = pending;
    moderate.mutate(
      { target: 'posts', id: req.id, action: req.action, note },
      {
        onSuccess: () => {
          setPending(null);
          if ((data?.items.length ?? 0) <= 1 && page > 0 && status) setPage((p) => Math.max(0, p - 1));
        },
        onError: () => setPending(null),
      },
    );
  };

  // Every filter change goes back to the first page
  const filter = (setter) => (e) => { setter(e.target.value); setPage(0); };

  return (
    <>
      <PageHeader title="Bài viết"
                  subtitle="Tìm bài viết theo nội dung hoặc người đăng, ẩn bài vi phạm và bỏ ẩn khi cần." />
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', mb: 2 }}>
        <TextField size="small" label="Từ khóa trong nội dung" value={text} sx={{ width: 260, maxWidth: '100%' }}
                   onChange={filter(setText)} />
        <TextField size="small" label="Người đăng (tên, email, mã SV)" value={authorText}
                   sx={{ width: 260, maxWidth: '100%' }} onChange={filter(setAuthorText)} />
        <TextField select size="small" label="Trạng thái" value={status} sx={{ minWidth: 170 }}
                   onChange={filter(setStatus)}>
          <MenuItem value="">Tất cả</MenuItem>
          {['VISIBLE', 'HIDDEN'].map((s) => <MenuItem key={s} value={s}>{STATE_LABEL[s]}</MenuItem>)}
        </TextField>
        <TextField select size="small" label="Báo cáo" value={reported} sx={{ minWidth: 210 }}
                   onChange={filter(setReported)}>
          {REPORTED.map(([value, label]) => <MenuItem key={value} value={value}>{label}</MenuItem>)}
        </TextField>
      </Stack>

      {moderate.isError && <Alert severity="error" sx={{ mb: 2 }}>{getErrorMessage(moderate.error)}</Alert>}
      {isError && <Paper sx={{ mb: 2 }}><ErrorState error={error} onRetry={refetch} compact /></Paper>}

      {isLoading ? <LoadingState /> : (
      <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
        <Table sx={{ minWidth: 880 }}>
          <caption id={captionId} className="visually-hidden">Danh sách bài viết quản trị</caption>
          <TableHead>
            <TableRow>
              <TableCell>Nội dung</TableCell><TableCell>Người đăng</TableCell><TableCell>Nhóm</TableCell>
              <TableCell>Ngày đăng</TableCell>
              <TableCell align="center" title="Số báo cáo đang chờ xử lý">Báo cáo</TableCell>
              <TableCell>Trạng thái</TableCell><TableCell align="right" />
            </TableRow>
          </TableHead>
          <TableBody>
            {(data?.items ?? []).map((p) => (
              <TableRow key={p.id}>
                <TableCell sx={{ maxWidth: 340 }}>
                  <Link href={`/posts/${p.id}`} target="_blank" rel="noreferrer" underline="hover"
                        sx={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical',
                              overflow: 'hidden', overflowWrap: 'break-word' }}>
                    {stripMarkup(p.excerpt)}
                  </Link>
                </TableCell>
                <TableCell>
                  {p.author
                    ? <Link href={`/users/${p.author.id}`} target="_blank" rel="noreferrer">{p.author.fullName}</Link>
                    : '—'}
                  {p.anonymous && (
                    <Typography variant="caption" color="text.secondary" display="block">Đăng ẩn danh</Typography>
                  )}
                </TableCell>
                <TableCell>
                  {p.groupId
                    ? <Link href={`/groups/${p.groupId}`} target="_blank" rel="noreferrer">{p.groupName ?? `#${p.groupId}`}</Link>
                    : <Typography variant="body2" color="text.secondary">—</Typography>}
                </TableCell>
                <TableCell>{new Date(p.createdAt).toLocaleDateString('vi-VN')}</TableCell>
                <TableCell align="center">
                  {p.pendingReports > 0
                    ? <Chip size="small" color="warning" label={p.pendingReports} />
                    : <Typography variant="body2" color="text.secondary">0</Typography>}
                </TableCell>
                <TableCell>
                  <Chip size="small" label={STATE_LABEL[p.status]}
                        color={p.status === 'HIDDEN' ? 'error' : 'success'} />
                </TableCell>
                <TableCell align="right">
                  {p.status === 'VISIBLE' && (
                    <Button size="small" color="error" disabled={moderate.isPending} onClick={() => setPending({ id: p.id, action: 'hide' })}>Ẩn</Button>
                  )}
                  {p.status === 'HIDDEN' && (
                    <Button size="small" disabled={moderate.isPending} onClick={() => setPending({ id: p.id, action: 'unhide' })}>Bỏ ẩn</Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
            {data && data.items.length === 0 && (
              <TableRow>
                <TableCell colSpan={7} align="center" sx={{ py: 4, color: 'text.secondary' }}>
                  Không có bài viết nào phù hợp.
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
