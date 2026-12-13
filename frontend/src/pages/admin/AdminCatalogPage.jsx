import { useId, useState } from 'react';
import { Link as RouterLink, useSearchParams } from 'react-router-dom';
import {
  Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, Link, MenuItem, Pagination,
  Paper, Stack, Tab, Table, TableBody, TableCell, TableHead, TableRow, Tabs, TextField, Tooltip,
} from '@mui/material';
import { Pencil, Plus, Trash2 } from 'lucide-react';
import { useAdminList, useCatalog, useCatalogMutations } from '../../hooks/useAdmin';
import { useDebounce } from '../../hooks/useDebounce';
import { getErrorMessage } from '../../utils/errors';
import { fold } from '../../utils/richText';
import PageHeader from '../../components/ui/PageHeader';
import ConfirmDialog from '../../components/ui/ConfirmDialog';
import { ErrorState, LoadingState } from '../../components/ui/States';

const TABS = [
  ['faculties', 'Khoa/Viện'], ['majors', 'Chuyên ngành'], ['courses', 'Học phần'], ['tags', 'Thẻ chủ đề'],
];
const NOUN = { faculties: 'khoa', majors: 'chuyên ngành', courses: 'học phần', tags: 'thẻ' };

export default function AdminCatalogPage() {
  const [params, setParams] = useSearchParams();
  const kind = TABS.some(([k]) => k === params.get('tab')) ? params.get('tab') : 'faculties';
  const [editing, setEditing] = useState(null);       // { kind, item } (item null = new)
  const [deleting, setDeleting] = useState(null);     // { kind, item }
  const { save, remove } = useCatalogMutations();

  return (
    <>
      <PageHeader title="Danh mục"
                  subtitle="Khoa, chuyên ngành, học phần và thẻ chủ đề dùng trong hồ sơ, bài viết và nhóm. Mã được lưu chữ in hoa."
                  action={<Button variant="contained" startIcon={<Plus size={18} />} onClick={() => setEditing({ kind, item: null })}>
                    Thêm {NOUN[kind]}
                  </Button>} />
      <Tabs value={kind} onChange={(_, v) => { remove.reset(); setParams({ tab: v }); }}
            variant="scrollable" allowScrollButtonsMobile aria-label="Loại danh mục"
            sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}>
        {TABS.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
      </Tabs>

      {remove.isError && (
        // 409 while the item is still used by profiles, posts or groups
        <Alert severity="error" onClose={() => remove.reset()} sx={{ mb: 2 }}>{getErrorMessage(remove.error)}</Alert>
      )}

      {kind === 'courses'
        ? <CourseTable onEdit={(item) => setEditing({ kind, item })} onDelete={(item) => setDeleting({ kind, item })} />
        : <SimpleTable key={kind} kind={kind} onEdit={(item) => setEditing({ kind, item })} onDelete={(item) => setDeleting({ kind, item })} />}

      {editing && (
        <CatalogDialog key={`${editing.kind}-${editing.item?.id ?? 'new'}`} kind={editing.kind} item={editing.item} save={save}
                       onClose={() => { setEditing(null); save.reset(); }} />
      )}
      <ConfirmDialog open={Boolean(deleting)} danger busy={remove.isPending}
                     title={deleting ? `Xóa ${NOUN[deleting.kind]}?` : ''}
                     text={deleting && `“${deleting.item.name}” sẽ bị xóa. Không xóa được khi còn đang được sử dụng.`}
                     confirmLabel="Xóa" onClose={() => setDeleting(null)}
                     onConfirm={() => remove.mutate({ kind: deleting.kind, id: deleting.item.id }, { onSettled: () => setDeleting(null) })} />
    </>
  );
}

// ---------- faculties, majors, tags: short lists, filtered in the browser ----------

function SimpleTable({ kind, onEdit, onDelete }) {
  const captionId = useId();
  const query = useCatalog(kind);
  const { data: faculties = [] } = useCatalog('faculties', kind === 'majors');
  const [text, setText] = useState('');
  const [facultyId, setFacultyId] = useState('');
  const facultyName = (id) => faculties.find((f) => f.id === id)?.name ?? '';

  if (query.isLoading) return <LoadingState />;
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;

  const needle = fold(text.trim());
  const rows = query.data
    .filter((r) => !needle || fold(`${r.code ?? ''} ${r.name}`).includes(needle))
    .filter((r) => kind !== 'majors' || facultyId === '' || r.facultyId === facultyId);

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', mb: 2 }}>
        <TextField size="small" label={kind === 'tags' ? 'Tên thẻ' : 'Mã hoặc tên'} value={text}
                   onChange={(e) => setText(e.target.value)} sx={{ width: 280, maxWidth: '100%' }} />
        {kind === 'majors' && (
          <TextField select size="small" label="Khoa/Viện" value={facultyId} sx={{ minWidth: 220 }}
                     onChange={(e) => setFacultyId(e.target.value)}>
            <MenuItem value="">Tất cả</MenuItem>
            {faculties.map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
          </TextField>
        )}
      </Stack>
      <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
        <Table sx={{ minWidth: 560 }}>
          <caption id={captionId} className="visually-hidden">
            Danh sách {TABS.find(([k]) => k === kind)?.[1]?.toLowerCase() ?? 'danh mục'}
          </caption>
          <TableHead>
            <TableRow>
              {kind !== 'tags' && <TableCell>Mã</TableCell>}
              <TableCell>Tên</TableCell>
              {kind === 'majors' && <TableCell>Khoa/Viện</TableCell>}
              <TableCell align="right" />
            </TableRow>
          </TableHead>
          <TableBody>
            {rows.map((r) => (
              <TableRow key={r.id} hover>
                {kind !== 'tags' && <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{r.code ?? ''}</TableCell>}
                <TableCell>{kind === 'tags' ? `#${r.name}` : r.name}</TableCell>
                {kind === 'majors' && <TableCell>{facultyName(r.facultyId)}</TableCell>}
                <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                  <RowActions onEdit={() => onEdit(r)} onDelete={() => onDelete(r)} />
                </TableCell>
              </TableRow>
            ))}
            {rows.length === 0 && (
              <TableRow>
                <TableCell colSpan={kind === 'majors' ? 4 : kind === 'tags' ? 2 : 3} align="center" sx={{ py: 4, color: 'text.secondary' }}>
                  Không có mục nào.
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
      </Paper>
    </>
  );
}

// ---------- courses: paged on the server, with their post and group counts ----------

function CourseTable({ onEdit, onDelete }) {
  const captionId = useId();
  const { data: faculties = [] } = useCatalog('faculties');
  const [text, setText] = useState('');
  const [facultyId, setFacultyId] = useState('');
  const [page, setPage] = useState(0);
  const q = useDebounce(text.trim(), 300);
  const params = { ...(q && { q }), ...(facultyId !== '' && { facultyId }) };
  const { data, isLoading, isError, error, refetch } = useAdminList('courses', params, page);

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', mb: 2 }}>
        <TextField size="small" label="Mã hoặc tên học phần" value={text} sx={{ width: 280, maxWidth: '100%' }}
                   onChange={(e) => { setText(e.target.value); setPage(0); }} />
        <TextField select size="small" label="Khoa phụ trách" value={facultyId} sx={{ minWidth: 220 }}
                   onChange={(e) => { setFacultyId(e.target.value); setPage(0); }}>
          <MenuItem value="">Tất cả</MenuItem>
          {faculties.map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
        </TextField>
      </Stack>
      {isError && <Paper sx={{ mb: 2 }}><ErrorState compact error={error} onRetry={refetch} /></Paper>}
      {isLoading ? <LoadingState /> : (
        <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
          <Table sx={{ minWidth: 820 }}>
            <caption id={captionId} className="visually-hidden">Danh sách học phần</caption>
            <TableHead>
              <TableRow>
                <TableCell>Mã học phần</TableCell><TableCell>Tên học phần</TableCell>
                <TableCell align="right">Số tín chỉ</TableCell><TableCell>Khoa phụ trách</TableCell>
                <TableCell align="right">Bài viết</TableCell><TableCell align="right">Nhóm</TableCell>
                <TableCell align="right" />
              </TableRow>
            </TableHead>
            <TableBody>
              {(data?.items ?? []).map((c) => (
                <TableRow key={c.id} hover>
                  <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{c.code}</TableCell>
                  <TableCell>
                    <Link component={RouterLink} to={`/courses/${c.id}`} target="_blank" rel="noopener noreferrer" underline="hover">{c.name}</Link>
                  </TableCell>
                  <TableCell align="right">{c.credits ?? ''}</TableCell>
                  <TableCell>{c.faculty?.name ?? ''}</TableCell>
                  <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>{c.postCount ?? 0}</TableCell>
                  <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>{c.groupCount ?? 0}</TableCell>
                  <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                    <RowActions onEdit={() => onEdit(c)} onDelete={() => onDelete(c)} />
                  </TableCell>
                </TableRow>
              ))}
              {data?.items.length === 0 && (
                <TableRow><TableCell colSpan={7} align="center" sx={{ py: 4, color: 'text.secondary' }}>Không có học phần nào phù hợp.</TableCell></TableRow>
              )}
            </TableBody>
          </Table>
        </Paper>
      )}
      {data && (data.totalElements > data.size || page > 0) && (
        <Box display="flex" justifyContent="center" mt={2}>
          <Pagination page={Math.min(page + 1, Math.max(1, Math.ceil(data.totalElements / data.size)))}
                      count={Math.max(1, Math.ceil(data.totalElements / data.size))}
                      onChange={(_, value) => setPage(value - 1)} />
        </Box>
      )}
    </>
  );
}

function RowActions({ onEdit, onDelete }) {
  return (
    <>
      <Tooltip title="Sửa"><IconButton size="small" aria-label="Sửa" onClick={onEdit}><Pencil size={16} /></IconButton></Tooltip>
      <Tooltip title="Xóa">
        <IconButton size="small" aria-label="Xóa" onClick={onDelete} sx={{ color: 'error.main' }}><Trash2 size={16} /></IconButton>
      </Tooltip>
    </>
  );
}

// ---------- create / edit ----------

const toForm = (kind, item) => ({
  code: item?.code ?? '',
  name: item?.name ?? '',
  facultyId: kind === 'courses' ? (item?.faculty?.id ?? '') : (item?.facultyId ?? ''),
  credits: item?.credits ?? '',
});

/** The request body the backend expects for each kind */
function bodyOf(kind, form) {
  const code = form.code.trim().toUpperCase();
  const name = form.name.trim();
  if (kind === 'faculties') return { code, name };
  if (kind === 'majors') return { code, name, facultyId: form.facultyId };
  if (kind === 'courses') return { code, name, facultyId: form.facultyId, credits: Number(form.credits) };
  return { name };
}

const NAME_MAX = { faculties: 150, majors: 150, courses: 200, tags: 50 };

function CatalogDialog({ kind, item, save, onClose }) {
  const { data: faculties = [] } = useCatalog('faculties');
  const [form, setForm] = useState(() => toForm(kind, item));
  const set = (name) => (e) => setForm((f) => ({ ...f, [name]: e.target.value }));

  const credits = Number(form.credits);
  const valid = form.name.trim()
    && (kind === 'tags' || form.code.trim())
    && (kind !== 'majors' && kind !== 'courses' ? true : form.facultyId !== '')
    && (kind !== 'courses' || (Number.isInteger(credits) && credits >= 1 && credits <= 20));

  const submit = (e) => {
    e?.preventDefault();
    if (!valid || save.isPending) return;
    save.mutate({ kind, id: item?.id, body: bodyOf(kind, form) }, { onSuccess: onClose });
  };

  return (
    <Dialog open onClose={() => !save.isPending && onClose()} fullWidth maxWidth="xs">
      <Box component="form" onSubmit={submit}>
        <DialogTitle>{item ? `Sửa ${NOUN[kind]}` : `Thêm ${NOUN[kind]}`}</DialogTitle>
        <DialogContent>
          {save.isError && <Alert severity="error" sx={{ mb: 1 }}>{getErrorMessage(save.error)}</Alert>}
          {kind !== 'tags' && (
            <TextField fullWidth margin="normal" label="Mã" required value={form.code} onChange={set('code')}
                       helperText="Tự động chuyển thành chữ in hoa"
                       slotProps={{ htmlInput: { maxLength: 20, style: { textTransform: 'uppercase' } } }} />
          )}
          <TextField fullWidth margin="normal" label={kind === 'tags' ? 'Tên thẻ' : 'Tên'} required value={form.name}
                     onChange={set('name')} autoFocus={kind === 'tags'} slotProps={{ htmlInput: { maxLength: NAME_MAX[kind] } }} />
          {(kind === 'majors' || kind === 'courses') && (
            <TextField select fullWidth margin="normal" label="Khoa/Viện" required
                       value={faculties.some((f) => f.id === form.facultyId) ? form.facultyId : ''}
                       onChange={set('facultyId')}>
              {faculties.map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
            </TextField>
          )}
          {kind === 'courses' && (
            <TextField fullWidth margin="normal" label="Số tín chỉ" type="number" required value={form.credits}
                       onChange={set('credits')} slotProps={{ htmlInput: { min: 1, max: 20 } }} />
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={save.isPending}>Hủy</Button>
          <Button type="submit" variant="contained" disabled={!valid || save.isPending}>
            {item ? 'Lưu' : 'Thêm'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}
