import { useState } from 'react';
import {
  Box, MenuItem, Pagination, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField,
} from '@mui/material';
import { useAdminList } from '../../hooks/useAdmin';
import { useDebounce } from '../../hooks/useDebounce';
import { useFaculties } from '../../hooks/useProfile';
import PageHeader from '../../components/ui/PageHeader';
import { ErrorState, LoadingState } from '../../components/ui/States';

const count = (n) => (n ?? 0).toLocaleString('vi-VN');

export default function AdminCoursesPage() {
  const [text, setText] = useState('');
  const [facultyId, setFacultyId] = useState('');
  const [page, setPage] = useState(0);
  const q = useDebounce(text.trim(), 300);
  const { data: faculties = [] } = useFaculties();

  const params = { ...(q && { q }), ...(facultyId !== '' && { facultyId }) };
  const { data, isLoading, isError, error, refetch } = useAdminList('courses', params, page);

  // Every filter change goes back to the first page
  const filter = (setter) => (e) => { setter(e.target.value); setPage(0); };

  return (
    <>
      <PageHeader title="Học phần"
                  subtitle="Danh sách học phần cùng số bài viết và nhóm học tập gắn với từng học phần." />
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', mb: 2 }}>
        <TextField size="small" label="Mã hoặc tên học phần" value={text} sx={{ width: 320, maxWidth: '100%' }}
                   onChange={filter(setText)} />
        <TextField select size="small" label="Khoa phụ trách" value={facultyId} sx={{ minWidth: 220 }}
                   onChange={filter(setFacultyId)}>
          <MenuItem value="">Tất cả</MenuItem>
          {faculties.map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
        </TextField>
      </Stack>

      {isError ? (
        <Paper><ErrorState error={error} onRetry={refetch} /></Paper>
      ) : isLoading ? (
        <LoadingState />
      ) : (
        <Paper sx={{ overflowX: 'auto' }}>
          <Table sx={{ minWidth: 760 }}>
            <TableHead>
              <TableRow>
                <TableCell>Mã học phần</TableCell><TableCell>Tên học phần</TableCell>
                <TableCell align="right">Số tín chỉ</TableCell><TableCell>Khoa phụ trách</TableCell>
                <TableCell align="right">Số bài viết</TableCell><TableCell align="right">Số nhóm</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {data.items.map((c) => (
                <TableRow key={c.id}>
                  <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{c.code}</TableCell>
                  <TableCell>{c.name}</TableCell>
                  <TableCell align="right">{c.credits ?? ''}</TableCell>
                  <TableCell>{c.faculty?.name ?? c.facultyName ?? ''}</TableCell>
                  <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>{count(c.postCount)}</TableCell>
                  <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>{count(c.groupCount)}</TableCell>
                </TableRow>
              ))}
              {data.items.length === 0 && (
                <TableRow>
                  <TableCell colSpan={6} align="center" sx={{ py: 4, color: 'text.secondary' }}>
                    Không có học phần nào phù hợp.
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </Paper>
      )}

      {data && data.totalElements > data.size && (
        <Box display="flex" justifyContent="center" mt={2}>
          <Pagination page={page + 1} count={Math.ceil(data.totalElements / data.size)}
                      onChange={(_, value) => setPage(value - 1)} />
        </Box>
      )}
    </>
  );
}
