import { useState } from 'react';
import {
  Alert, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, Stack, Tab, Tabs,
  TextField, Tooltip, Typography,
} from '@mui/material';
import { CalendarClock, Plus, Trash2 } from 'lucide-react';
import { useGroupAction, useGroupDeadlines } from '../../hooks/useGroups';
import { getErrorMessage } from '../../utils/errors';
import { dueDate, dueLabel, dueTone } from '../../utils/deadline';
import { toLocalDateTime } from '../../utils/time';
import ConfirmDialog from '../ui/ConfirmDialog';
import DateTimePickerField from '../ui/DateTimePickerField';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';

const TONE_COLOR = { past: 'default', soon: 'warning', later: 'success' };
const PRIMARY_LABEL_SX = { fontSize: '1.0625rem', fontWeight: 600, '&.MuiInputLabel-shrink': { fontSize: '1.125rem' } };
const PRIMARY_INPUT_SX = { fontSize: '1.0625rem', fontWeight: 500 };

/** Deadlines of the group. Moderators add them (every member is notified) and delete them. */
export default function GroupDeadlinesTab({ group }) {
  const [past, setPast] = useState(false);
  const [creating, setCreating] = useState(false);
  const [deleting, setDeleting] = useState(null);
  const [deleteError, setDeleteError] = useState('');
  const query = useGroupDeadlines(group.id, past);
  const action = useGroupAction(group.id);

  return (
    <>
      <Stack direction="row" sx={{ alignItems: 'center', px: 1, borderBottom: 1, borderColor: 'divider' }}>
        <Tabs value={past ? 'past' : 'upcoming'} onChange={(_, v) => setPast(v === 'past')}
              aria-label="Lọc hạn nộp" sx={{ flex: 1 }}>
          <Tab value="upcoming" label="Sắp đến hạn" />
          <Tab value="past" label="Đã qua" />
        </Tabs>
        {group.canModerate && (
          <Button size="small" startIcon={<Plus size={16} />} onClick={() => setCreating(true)} sx={{ mr: 1 }}>
            Thêm hạn nộp
          </Button>
        )}
      </Stack>

      {deleteError && <Alert severity="error" onClose={() => setDeleteError('')} sx={{ m: 2, mb: 0 }}>{deleteError}</Alert>}

      {query.isLoading && <LoadingState compact />}
      {query.isError && <ErrorState compact error={query.error} onRetry={() => query.refetch()} />}
      {query.data?.length === 0 && (
        <EmptyState compact icon={CalendarClock}
                    title={past ? 'Chưa có hạn nộp nào đã qua' : 'Không có hạn nộp sắp tới'}
                    description={!past && group.canModerate ? 'Thêm hạn nộp bài, lịch thi... để nhắc cả nhóm.' : undefined} />
      )}
      {query.data?.map((d) => {
        const tone = dueTone(d.dueAt);
        return (
          <Box key={d.id} sx={{ display: 'flex', gap: 1.5, px: 2, py: 1.5, '& + &': { borderTop: 1, borderColor: 'divider' } }}>
            <Box sx={{ width: 40, height: 40, borderRadius: 2, flexShrink: 0, display: 'grid', placeItems: 'center',
                       bgcolor: 'surface.sage', color: 'primary.dark' }}>
              <CalendarClock size={20} />
            </Box>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Stack direction="row" spacing={1} useFlexGap sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                <Typography variant="subtitle1" sx={{ overflowWrap: 'anywhere' }}>{d.title}</Typography>
                <Chip size="small" color={TONE_COLOR[tone]} variant={tone === 'past' ? 'outlined' : 'filled'}
                      label={dueLabel(d.dueAt)} />
              </Stack>
              <Typography variant="body1" color="text.secondary" sx={{ mt: 0.25 }}>Hạn: {dueDate(d.dueAt)}</Typography>
              {d.description && (
                <Typography variant="body2" sx={{ mt: 0.5, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
                  {d.description}
                </Typography>
              )}
              {d.createdBy && (
                <Typography variant="caption" color="text.secondary">Thêm bởi {d.createdBy.fullName}</Typography>
              )}
            </Box>
            {d.canDelete && (
              <Tooltip title="Xóa hạn nộp">
                <IconButton size="small" aria-label={`Xóa hạn nộp ${d.title}`} onClick={() => setDeleting(d)}
                            sx={{ alignSelf: 'flex-start' }}>
                  <Trash2 size={17} />
                </IconButton>
              </Tooltip>
            )}
          </Box>
        );
      })}

      <DeadlineDialog open={creating} onClose={() => setCreating(false)} action={action} />
      <ConfirmDialog open={Boolean(deleting)} danger busy={action.isPending} title="Xóa hạn nộp?"
                     text={deleting && `“${deleting.title}” sẽ bị xóa khỏi lịch của nhóm.`} confirmLabel="Xóa"
                     onClose={() => setDeleting(null)}
                     onConfirm={() => {
                       setDeleteError('');
                       action.mutate(
                         { action: 'deleteDeadline', deadlineId: deleting.id },
                         {
                           onError: (e) => setDeleteError(getErrorMessage(e)),
                           onSettled: () => setDeleting(null),
                         },
                       );
                     }} />
    </>
  );
}

function DeadlineDialog({ open, onClose, action }) {
  const [form, setForm] = useState({ title: '', description: '', dueAt: '' });
  const [error, setError] = useState('');
  if (!open) return null;

  const set = (name) => (e) => setForm((f) => ({ ...f, [name]: e.target.value }));
  const resetAndClose = () => { setForm({ title: '', description: '', dueAt: '' }); setError(''); onClose(); };
  const requestClose = () => { if (!action.isPending) resetAndClose(); };

  const submit = (e) => {
    e.preventDefault();
    setError('');
    if (!form.title.trim()) {
      setError('Vui lòng nhập tiêu đề hạn nộp');
      return;
    }
    if (!form.dueAt) {
      setError('Vui lòng chọn thời hạn');
      return;
    }
    const due = new Date(form.dueAt);
    if (!(due.getTime() > Date.now())) {
      setError('Hạn nộp phải ở trong tương lai');
      return;
    }
    action.mutate({
      action: 'createDeadline',
      body: { title: form.title.trim(), description: form.description.trim() || null, dueAt: toLocalDateTime(due) },
    }, { onSuccess: resetAndClose, onError: (err) => setError(getErrorMessage(err)) });
  };

  return (
    <Dialog open onClose={requestClose} fullWidth maxWidth="xs"
            slotProps={{ paper: { component: 'form', onSubmit: submit, noValidate: true } }}>
      <DialogTitle>Thêm hạn nộp</DialogTitle>
      <DialogContent>
        {error && <Alert severity="error" role="alert" sx={{ mb: 1 }}>{error}</Alert>}
        <TextField fullWidth margin="normal" name="title" label="Tiêu đề" required value={form.title} onChange={set('title')}
                   placeholder="VD: Nộp bài tập lớn chương 3"
                   slotProps={{
                     inputLabel: { sx: PRIMARY_LABEL_SX },
                     input: { sx: PRIMARY_INPUT_SX },
                     htmlInput: { maxLength: 200 },
                   }} />
        <DateTimePickerField
          name="dueAt"
          label="Thời hạn"
          required
          disablePast
          defaultTime="23:59"
          inputLabelSx={PRIMARY_LABEL_SX}
          inputTextSx={PRIMARY_INPUT_SX}
          value={form.dueAt}
          onChange={(val) => {
            setForm((f) => ({ ...f, dueAt: val }));
            if (error) setError('');
          }}
        />
        <TextField fullWidth margin="normal" name="description" label="Mô tả (không bắt buộc)" multiline minRows={2}
                   value={form.description} onChange={set('description')} slotProps={{ htmlInput: { maxLength: 1000 } }} />
        <Typography variant="caption" color="text.secondary">Mọi thành viên trong nhóm sẽ nhận được thông báo.</Typography>
      </DialogContent>
      <DialogActions>
        <Button type="button" onClick={requestClose} disabled={action.isPending}>Hủy</Button>
        <Button type="submit" variant="contained" disabled={!form.title.trim() || !form.dueAt || action.isPending}>
          {action.isPending ? 'Đang thêm...' : 'Thêm'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
