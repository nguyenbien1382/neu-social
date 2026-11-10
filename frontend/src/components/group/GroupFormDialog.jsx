import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert, Autocomplete, Avatar, Button, Dialog, DialogActions, DialogContent, DialogTitle,
  FormControlLabel, Radio, RadioGroup, Stack, Switch, TextField, Typography,
} from '@mui/material';
import { fileApi } from '../../api/fileApi';
import { useCourses } from '../../hooks/usePosts';
import { useMajors } from '../../hooks/useProfile';
import { useSaveGroup } from '../../hooks/useGroups';
import { shrinkImage } from '../../utils/image';
import { getErrorMessage } from '../../utils/errors';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];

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
    cohort: group?.cohort ?? '',
    privacy: group?.privacy ?? 'PUBLIC',
    requiresApproval: group?.requiresApproval ?? false,
  }), [group]);

  const [form, setForm] = useState(initial);
  const [avatarFile, setAvatarFile] = useState(null);
  const [preview, setPreview] = useState(null);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [confirmClose, setConfirmClose] = useState(false);

  useEffect(() => () => preview && URL.revokeObjectURL(preview), [preview]);

  const isDirty = avatarFile !== null || JSON.stringify(form) !== JSON.stringify(initial);
  const nameOk = form.name.trim().length >= 3;
  const set = (name, value) => setForm((f) => ({ ...f, [name]: value }));

  const pickAvatar = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!IMAGE_TYPES.includes(file.type)) return setError('Chỉ chấp nhận ảnh JPG, PNG, GIF hoặc WEBP');
    try {
      const small = await shrinkImage(file, 512);
      setError('');
      setAvatarFile(small);
      setPreview(URL.createObjectURL(small));
    } catch {
      setError('Không đọc được ảnh này, hãy thử ảnh khác');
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

          <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 2 }}>
            <Avatar variant="rounded" src={preview ?? group?.avatarUrl ?? undefined} sx={{ width: 72, height: 72 }}>
              {form.name[0]}
            </Avatar>
            <Button variant="outlined" component="label">
              Ảnh đại diện nhóm
              <input hidden type="file" accept={IMAGE_TYPES.join(',')} onChange={pickAvatar} />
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

          <Stack direction="row" spacing={2} sx={{ mt: 2 }}>
            <Autocomplete fullWidth options={majors} getOptionLabel={(m) => m.name}
                          value={majors.find((m) => m.id === form.majorId) ?? null}
                          onChange={(_, m) => set('majorId', m?.id ?? null)}
                          renderInput={(params) => <TextField {...params} label="Chuyên ngành" />} />
            <TextField label="Khóa" type="number" sx={{ width: 120 }}
                       value={form.cohort} onChange={(e) => set('cohort', e.target.value)}
                       slotProps={{ htmlInput: { min: 1, max: 99 } }} />
          </Stack>

          <Typography variant="subtitle2" sx={{ mt: 3 }}>Quyền riêng tư</Typography>
          <RadioGroup value={form.privacy} onChange={(e) => set('privacy', e.target.value)}>
            <FormControlLabel value="PUBLIC" control={<Radio />}
                              label="Công khai: ai cũng xem được bài viết, thành viên và tài liệu" />
            <FormControlLabel value="PRIVATE" control={<Radio />}
                              label="Riêng tư: chỉ thành viên xem được nội dung, tham gia cần được duyệt" />
          </RadioGroup>

          <FormControlLabel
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
                  disabled={submitting || !nameOk || (isEdit && !isDirty)}>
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
