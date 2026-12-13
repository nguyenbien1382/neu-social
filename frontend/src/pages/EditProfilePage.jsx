import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert, Avatar, Box, Button, Dialog, DialogActions, DialogContent,
  DialogTitle, MenuItem, Paper, Stack, TextField,
} from '@mui/material';
import { Camera } from 'lucide-react';
import { useFaculties, useMajors, useMyProfile, useUpdateProfile } from '../hooks/useProfile';
import { fileApi } from '../api/fileApi';
import { getErrorMessage } from '../utils/errors';
import PageHeader from '../components/ui/PageHeader';
import { ErrorState, LoadingState } from '../components/ui/States';

const MAX_AVATAR_BYTES = 5 * 1024 * 1024;
const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];

export default function EditProfilePage() {
  const profile = useMyProfile();
  const faculties = useFaculties();
  const majors = useMajors();

  if (profile.isLoading || faculties.isLoading || majors.isLoading) {
    return <LoadingState />;
  }
  if (profile.isError) {
    return (
      <Paper sx={{ maxWidth: 640, mx: 'auto' }}>
        <ErrorState error={profile.error} onRetry={() => profile.refetch()} />
      </Paper>
    );
  }
  if (faculties.isError || majors.isError) {
    return (
      <Paper sx={{ maxWidth: 640, mx: 'auto' }}>
        <ErrorState error={faculties.error ?? majors.error}
                    onRetry={() => { faculties.refetch(); majors.refetch(); }} />
      </Paper>
    );
  }

  return <EditProfileForm profile={profile.data} faculties={faculties.data ?? []} majors={majors.data ?? []} />;
}

function toForm(p) {
  return {
    fullName: p.fullName ?? '',
    bio: p.bio ?? '',
    facultyId: p.faculty?.id ?? '',
    majorId: p.major?.id ?? '',
    className: p.className ?? '',
    cohort: p.cohort != null ? String(p.cohort) : '',
    visibility: p.visibility,
  };
}

function EditProfileForm({ profile, faculties, majors }) {
  const navigate = useNavigate();
  const updateProfile = useUpdateProfile();
  const initial = useMemo(() => toForm(profile), [profile]);

  const [form, setForm] = useState(initial);
  const [avatarFile, setAvatarFile] = useState(null);
  const [preview, setPreview] = useState(null);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);

  const profileUrl = `/users/${profile.id}`;
  const majorOptions = majors.filter((m) => m.facultyId === form.facultyId);
  const isDirty = avatarFile !== null || JSON.stringify(form) !== JSON.stringify(initial);

  // Free the preview URL when it changes or the page closes
  useEffect(() => () => preview && URL.revokeObjectURL(preview), [preview]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((f) => (name === 'facultyId' ? { ...f, facultyId: value, majorId: '' } : { ...f, [name]: value }));
  };

  const handleAvatarPick = (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';                       // allow picking the same file again
    if (!file) return;
    if (!IMAGE_TYPES.includes(file.type)) return setError('Chỉ chấp nhận ảnh JPG, PNG, GIF hoặc WEBP');
    if (file.size > MAX_AVATAR_BYTES) return setError('Ảnh tối đa 5 MB');
    setError('');
    setAvatarFile(file);
    setPreview(URL.createObjectURL(file));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const fullName = form.fullName.trim();
    if (!fullName) {
      setError('Họ và tên không được để trống');
      return;
    }
    setSubmitting(true);
    try {
      // 1. Upload the new avatar only now, when the user presses Lưu
      const avatarFileId = avatarFile ? (await fileApi.upload(avatarFile)).id : null;
      // 2. Save the profile
      await updateProfile.mutateAsync({
        fullName,
        bio: form.bio,
        majorId: form.majorId === '' ? null : form.majorId,
        className: form.className.trim(),
        cohort: form.cohort === '' ? null : Number(form.cohort),
        visibility: form.visibility,
        avatarFileId,
      });
      navigate(profileUrl, { state: { message: 'Cập nhật hồ sơ thành công' } });
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  // UC01 alternative flow 4.1
  const handleCancel = () => (isDirty ? setConfirmCancel(true) : navigate(profileUrl));

  return (
    <Box sx={{ maxWidth: 640, mx: 'auto' }}>
    <PageHeader title="Chỉnh sửa hồ sơ" subtitle="Thông tin này hiển thị trên trang cá nhân của bạn." />
    <Paper sx={{ p: { xs: 2, sm: 4 } }}>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <Box component="form" onSubmit={handleSubmit}>
        <Stack direction="row" spacing={2.5}
               sx={{ alignItems: 'center', mb: 2, p: 2, borderRadius: 3, bgcolor: 'surface.muted' }}>
          <Avatar src={preview ?? profile.avatarUrl ?? undefined}
                  sx={{ width: 88, height: 88, fontSize: 34, border: 3, borderColor: 'background.paper', boxShadow: 1 }}>
            {form.fullName?.[0]}
          </Avatar>
          <Button variant="outlined" component="label" disabled={submitting} startIcon={<Camera size={17} />}>
            Đổi ảnh đại diện
            <input hidden type="file" accept={IMAGE_TYPES.join(',')} disabled={submitting} onChange={handleAvatarPick} />
          </Button>
        </Stack>

        <TextField name="fullName" label="Họ và tên" autoComplete="name" fullWidth margin="normal" required
                   value={form.fullName} onChange={handleChange} slotProps={{ htmlInput: { maxLength: 100 } }} />

        <TextField name="bio" label="Giới thiệu" fullWidth margin="normal" multiline minRows={3}
                   value={form.bio} onChange={handleChange} slotProps={{ htmlInput: { maxLength: 500 } }}
                   helperText={`${form.bio.length}/500`} />

        <TextField select name="facultyId" label="Khoa/Viện" fullWidth margin="normal"
                   value={form.facultyId} onChange={handleChange}>
          <MenuItem value="">-- Chưa chọn --</MenuItem>
          {faculties.map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
        </TextField>

        <TextField select name="majorId" label="Chuyên ngành" fullWidth margin="normal"
                   value={form.majorId} onChange={handleChange} disabled={form.facultyId === ''}
                   helperText={form.facultyId !== '' && form.majorId === '' ? 'Hãy chọn chuyên ngành để lưu thông tin khoa/viện' : undefined}>
          <MenuItem value="">-- Chưa chọn --</MenuItem>
          {majorOptions.map((m) => <MenuItem key={m.id} value={m.id}>{m.name}</MenuItem>)}
        </TextField>

        <Stack direction="row" spacing={2}>
          <TextField name="className" label="Lớp" fullWidth margin="normal"
                     value={form.className} onChange={handleChange} slotProps={{ htmlInput: { maxLength: 50 } }} />
          <TextField name="cohort" label="Khóa" type="number" fullWidth margin="normal"
                     value={form.cohort} onChange={handleChange} slotProps={{ htmlInput: { min: 1, max: 99 } }} />
        </Stack>

        <TextField select name="visibility" label="Ai có thể xem hồ sơ" fullWidth margin="normal"
                   value={form.visibility} onChange={handleChange}>
          <MenuItem value="PUBLIC">Công khai</MenuItem>
          <MenuItem value="FRIENDS">Bạn bè</MenuItem>
          <MenuItem value="PRIVATE">Chỉ mình tôi</MenuItem>
        </TextField>

        <Stack direction="row" spacing={2} sx={{ justifyContent: 'flex-end', mt: 3 }}>
          <Button onClick={handleCancel} disabled={submitting}>Hủy</Button>
          <Button type="submit" variant="contained" disabled={submitting || !isDirty}>
            {submitting ? 'Đang lưu...' : 'Lưu thay đổi'}
          </Button>
        </Stack>
      </Box>

      <Dialog open={confirmCancel} onClose={() => setConfirmCancel(false)}>
        <DialogTitle>Bỏ các thay đổi chưa lưu?</DialogTitle>
        <DialogContent>Những thay đổi bạn vừa thực hiện sẽ không được lưu.</DialogContent>
        <DialogActions>
          <Button onClick={() => setConfirmCancel(false)}>Tiếp tục chỉnh sửa</Button>
          <Button color="error" onClick={() => navigate(profileUrl)}>Bỏ thay đổi</Button>
        </DialogActions>
      </Dialog>
    </Paper>
    </Box>
  );
}