import { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert, Autocomplete, Avatar, Button, Dialog, DialogActions, DialogContent, DialogTitle,
  FormControlLabel, Radio, RadioGroup, Stack, Switch, TextField, Typography,
} from '@mui/material';
import { Camera, Globe, Lock } from 'lucide-react';
import { fileApi } from '../../api/fileApi';
import { useCourses } from '../../hooks/usePosts';
import { useMajors } from '../../hooks/useProfile';
import { useSaveGroup } from '../../hooks/useGroups';
import { shrinkImage } from '../../utils/image';
import { getErrorMessage } from '../../utils/errors';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const MAX_IMAGE = 5 * 1024 * 1024;

// value, icon, title, what it means
const PRIVACY_OPTIONS = [
  ['PUBLIC', Globe, 'Công khai', 'Ai cũng xem được bài viết, thành viên và tài liệu.'],
  ['PRIVATE', Lock, 'Riêng tư', 'Chỉ thành viên xem được nội dung, tham gia cần được duyệt.'],
];

// Each privacy choice is a bordered card; the chosen one is tinted
const optionSx = (selected) => ({
  m: 0, px: 1, py: 0.75, alignItems: 'flex-start', borderRadius: 3, border: 1,
  borderColor: selected ? 'primary.main' : 'divider',
  bgcolor: selected ? 'surface.sage' : 'transparent',
  transition: 'background-color 160ms, border-color 160ms',
  '& .MuiFormControlLabel-label': { pt: 0.9, pb: 0.5 },
});

export default function GroupFormDialog({ open, onClose, group }) {
  if (!open) return null;
  return <FormBody onClose={onClose} group={group} />;
}

function FormBody({ onClose, group }) {
  const isEdit = Boolean(group);
  const navigate = useNavigate();
  const { data: courses = [] } = useCourses();
  const { data: majors = [] } = useMajors();
  const saveGroup = useSaveGroup();

  const initial = useMemo(() => ({
    name: group?.name ?? '',
    description: group?.description ?? '',
    courseId: group?.course?.id ?? null,
    majorId: group?.major?.id ?? null,
    cohort: group?.cohort != null ? String(group.cohort) : '',
    privacy: group?.privacy ?? 'PUBLIC',
    requiresApproval: group?.requiresApproval ?? false,
  }), [group]);

  const [form, setForm] = useState(initial);
  const [avatarFile, setAvatarFile] = useState(null);
  const [preview, setPreview] = useState(null);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [confirmClose, setConfirmClose] = useState(false);
  const mountedRef = useRef(true);
  const pickSeqRef = useRef(0);

  useEffect(() => {
    mountedRef.current = true;
    return () => { mountedRef.current = false; };
  }, []);
  useEffect(() => () => preview && URL.revokeObjectURL(preview), [preview]);

  const isDirty = avatarFile !== null || JSON.stringify(form) !== JSON.stringify(initial);
  const nameOk = form.name.trim().length >= 3;
  const cohortNum = Number(form.cohort);
  const cohortOk = form.cohort === '' || (Number.isInteger(cohortNum) && cohortNum >= 1 && cohortNum <= 99);
  const set = (name, value) => setForm((f) => ({ ...f, [name]: value }));

  const pickAvatar = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!IMAGE_TYPES.includes(file.type)) return setError('Chỉ chấp nhận ảnh JPG, PNG, GIF hoặc WEBP');
    const seq = ++pickSeqRef.current;
    try {
      const small = await shrinkImage(file, 512);
      if (!mountedRef.current || pickSeqRef.current !== seq) return;
      if (small.size > MAX_IMAGE) return setError('Ảnh tối đa 5 MB');
      setError('');
      setAvatarFile(small);
      setPreview(URL.createObjectURL(small));
    } catch {
      if (mountedRef.current && pickSeqRef.current === seq) {
        setError('Không đọc được ảnh này, hãy thử ảnh khác');
      }
    }
  };

  const handleSubmit = async () => {
    setError('');
    setSubmitting(true);
    try {
      const avatarFileId = avatarFile ? (await fileApi.upload(avatarFile)).id : null;
      const body = {
        ...form,
        cohort: form.cohort === '' ? null : Number(form.cohort),
        requiresApproval: form.privacy === 'PRIVATE' || form.requiresApproval,
        avatarFileId,
      };
      const saved = await saveGroup.mutateAsync({ id: group?.id, body });
      onClose();
      if (!isEdit) navigate(`/groups/${saved.id}`);        // UC04 step 8
    } catch (err) {
      setError(getErrorMessage(err));                        // UC04 flow 5.1
    } finally {
      setSubmitting(false);
    }
  };

  const requestClose = () => {                               // UC04 flow 4.1
    if (submitting) return;
    if (isDirty) setConfirmClose(true);
    else onClose();
  };

  return (
    <>
      <Dialog open onClose={requestClose} fullWidth maxWidth="sm">
        <DialogTitle>{isEdit ? 'Chỉnh sửa nhóm' : 'Tạo nhóm học tập'}</DialogTitle>
        <DialogContent dividers>
          {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

          <Stack direction="row" spacing={2}
                 sx={{ alignItems: 'center', mb: 2, p: 1.5, borderRadius: 3, bgcolor: 'surface.muted' }}>
            <Avatar variant="rounded" src={preview ?? group?.avatarUrl ?? undefined}
                    sx={{ width: 72, height: 72, fontSize: 28, borderRadius: 3, border: 3,
                          borderColor: 'background.paper', boxShadow: 1 }}>
              {form.name?.[0]}
            </Avatar>
            <Button variant="outlined" component="label" disabled={submitting} startIcon={<Camera size={17} />}>
              Ảnh đại diện nhóm
              <input hidden type="file" accept={IMAGE_TYPES.join(',')} disabled={submitting} onChange={pickAvatar} />
            </Button>
          </Stack>

          <TextField fullWidth required autoFocus label="Tên nhóm" margin="normal"
                     value={form.name} onChange={(e) => set('name', e.target.value)}
                     slotProps={{ htmlInput: { maxLength: 150 } }}
                     error={form.name.length > 0 && !nameOk}
                     helperText={form.name.length > 0 && !nameOk ? 'Tên nhóm cần ít nhất 3 ký tự' : ' '} />

          <TextField fullWidth multiline minRows={3} label="Mô tả" margin="dense"
                     value={form.description} onChange={(e) => set('description', e.target.value)}
                     slotProps={{ htmlInput: { maxLength: 5000 } }} />

          <Autocomplete sx={{ mt: 2 }} options={courses} getOptionLabel={(c) => `${c.code} - ${c.name}`}
                        value={courses.find((c) => c.id === form.courseId) ?? null}
                        onChange={(_, c) => set('courseId', c?.id ?? null)}
                        renderInput={(params) => <TextField {...params} label="Học phần (không bắt buộc)" />} />

          {/* Side by side from tablet up; stacked on phones, where 120px next to a dropdown is too tight */}
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mt: 2 }}>
            <Autocomplete fullWidth options={majors} getOptionLabel={(m) => m.name}
                          value={majors.find((m) => m.id === form.majorId) ?? null}
                          onChange={(_, m) => set('majorId', m?.id ?? null)}
                          renderInput={(params) => <TextField {...params} label="Chuyên ngành" />} />
            <TextField label="Khóa" type="number" sx={{ width: { xs: '100%', sm: 120 }, flexShrink: 0 }}
                       value={form.cohort} onChange={(e) => set('cohort', e.target.value)}
                       error={!cohortOk} helperText={!cohortOk ? 'Từ 1 đến 99' : undefined}
                       slotProps={{ htmlInput: { min: 1, max: 99 } }} />
          </Stack>

          <Typography variant="subtitle2" component="h3" sx={{ mt: 3, mb: 1 }}>Quyền riêng tư</Typography>
          <RadioGroup value={form.privacy} onChange={(e) => set('privacy', e.target.value)} sx={{ gap: 1 }}>
            {PRIVACY_OPTIONS.map(([value, Icon, title, text]) => (
              <FormControlLabel key={value} value={value} control={<Radio />} sx={optionSx(form.privacy === value)}
                                label={(
                                  <>
                                    <Typography variant="body2" component="span"
                                                sx={{ display: 'flex', alignItems: 'center', gap: 0.75,
                                                      fontWeight: 600, color: 'secondary.main' }}>
                                      <Icon size={15} /> {title}
                                    </Typography>
                                    <Typography variant="caption" color="text.secondary" component="span"
                                                sx={{ display: 'block' }}>
                                      {text}
                                    </Typography>
                                  </>
                                )} />
            ))}
          </RadioGroup>

          <FormControlLabel
            sx={{ mt: 1.5, ml: 0, gap: 0.5 }}
            control={<Switch checked={form.privacy === 'PRIVATE' || form.requiresApproval}
                             disabled={form.privacy === 'PRIVATE'}
                             onChange={(e) => set('requiresApproval', e.target.checked)} />}
            label="Duyệt thành viên trước khi cho tham gia" />
          {isEdit && group.requiresApproval && form.privacy === 'PUBLIC' && !form.requiresApproval && (
            <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
              Các yêu cầu đang chờ sẽ được duyệt tự động khi lưu.
            </Typography>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={requestClose} disabled={submitting}>Hủy</Button>
          <Button variant="contained" onClick={handleSubmit}
                  disabled={submitting || !nameOk || !cohortOk || (isEdit && !isDirty)}>
            {submitting ? 'Đang lưu...' : isEdit ? 'Lưu thay đổi' : 'Tạo nhóm'}
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={confirmClose} onClose={() => setConfirmClose(false)}>
        <DialogTitle>{isEdit ? 'Bỏ các thay đổi?' : 'Hủy tạo nhóm?'}</DialogTitle>
        <DialogContent>Thông tin bạn vừa nhập sẽ không được lưu.</DialogContent>
        <DialogActions>
          <Button onClick={() => setConfirmClose(false)}>Tiếp tục</Button>
          <Button color="error" onClick={onClose}>Bỏ</Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
