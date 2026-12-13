import { useState } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
import { Alert, Box, Button, InputAdornment, Link, MenuItem, Stack, TextField } from '@mui/material';
import AuthLayout from '../layouts/AuthLayout';
import PasswordField from '../components/ui/PasswordField';
import { authApi } from '../api/authApi';
import { useFaculties, useMajors } from '../hooks/useProfile';
import { getErrorMessage } from '../utils/errors';

const isStudentEmail = (email) => /@st\.neu\.edu\.vn$/i.test(email.trim());
/** "11221234@st.neu.edu.vn" -> "11221234"; anything else -> null */
const studentCodeOf = (email) => {
  const m = /^(\d{8})@st\.neu\.edu\.vn$/i.exec(email.trim());
  return m ? m[1] : null;
};

export default function RegisterPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({
    email: '',
    fullName: '',
    studentCode: '',
    facultyId: '',
    majorId: '',
    cohort: '',
    password: '',
    confirmPassword: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const faculties = useFaculties();
  const majors = useMajors();

  // The faculty only narrows the list of majors; the server derives it from the major
  const majorOptions = (majors.data ?? []).filter((m) => m.facultyId === form.facultyId);
  const catalogFailed = faculties.isError || majors.isError;

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((f) => {
      if (name === 'facultyId') return { ...f, facultyId: value, majorId: '' };
      // A student email already contains the student code: fill it in while the field is untouched
      if (name === 'email') {
        const code = studentCodeOf(value);
        const followsEmail = !f.studentCode || f.studentCode === studentCodeOf(f.email);
        return { ...f, email: value, ...(code && followsEmail && { studentCode: code }) };
      }
      return { ...f, [name]: value };
    });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    // Same rules as the backend, checked here so the student sees them before sending
    if (!form.fullName.trim()) {
      setError('Họ và tên không được để trống');
      return;
    }
    const code = form.studentCode.trim();
    if (code && !/^\d{8}$/.test(code)) {
      setError('Mã sinh viên gồm đúng 8 chữ số');
      return;
    }
    if (isStudentEmail(form.email) && code !== form.email.trim().split('@')[0]) {
      setError('Với email @st.neu.edu.vn, mã sinh viên phải trùng phần trước dấu @');
      return;
    }
    if (form.password.length < 8) {
      setError('Mật khẩu phải có ít nhất 8 ký tự');
      return;
    }
    if (form.password !== form.confirmPassword) {
      setError('Mật khẩu xác nhận không khớp');
      return;
    }

    const email = form.email.trim();
    setSubmitting(true);
    try {
      await authApi.register({
        email,
        fullName: form.fullName.trim(),
        studentCode: form.studentCode.trim() || null,
        majorId: form.majorId === '' ? null : form.majorId,
        cohort: form.cohort === '' ? null : Number(form.cohort),
        password: form.password,
      });
      navigate(`/verify?email=${encodeURIComponent(email)}`);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout
      title="Tạo tài khoản"
      subtitle="Tham gia cộng đồng sinh viên chỉ với vài bước."
      footer={<>Đã có tài khoản? <Link component={RouterLink} to="/login">Đăng nhập</Link></>}
    >

        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField name="email" label="Email" type="email" autoComplete="username" fullWidth margin="normal"
                     value={form.email} onChange={handleChange} required
                     slotProps={{ htmlInput: { maxLength: 255, spellCheck: false, enterKeyHint: 'next' } }}
                     helperText="Dùng email trường: @st.neu.edu.vn (sinh viên) hoặc @neu.edu.vn (giảng viên, cán bộ)" />
          <TextField name="fullName" label="Họ và tên" autoComplete="name" fullWidth margin="normal"
                     value={form.fullName} onChange={handleChange} required
                     slotProps={{ htmlInput: { maxLength: 100, enterKeyHint: 'next' } }} />
          <TextField name="studentCode" label="Mã sinh viên" fullWidth margin="normal"
                     value={form.studentCode} onChange={handleChange} required={isStudentEmail(form.email)}
                     slotProps={{ htmlInput: { inputMode: 'numeric', maxLength: 8, spellCheck: false, enterKeyHint: 'next' } }}
                     helperText={isStudentEmail(form.email)
                       ? 'Phải trùng phần trước @ của email sinh viên'
                       : '8 chữ số, bỏ trống nếu bạn không phải sinh viên'} />
          <TextField select name="facultyId" label="Khoa/Viện" fullWidth margin="normal"
                     value={form.facultyId} onChange={handleChange} disabled={faculties.isLoading}
                     error={catalogFailed}
                     helperText={catalogFailed ? 'Không tải được danh sách, bạn có thể bổ sung sau trong hồ sơ' : undefined}>
            <MenuItem value="">-- Chưa chọn --</MenuItem>
            {(faculties.data ?? []).map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
          </TextField>
          <Stack direction="row" spacing={2}>
            <TextField select name="majorId" label="Chuyên ngành" fullWidth margin="normal"
                       value={form.majorId} onChange={handleChange} disabled={form.facultyId === ''}
                       helperText={form.facultyId === '' ? 'Chọn khoa trước' : undefined}
                       sx={{ minWidth: 0 }}>
              <MenuItem value="">-- Chưa chọn --</MenuItem>
              {majorOptions.map((m) => <MenuItem key={m.id} value={m.id}>{m.name}</MenuItem>)}
            </TextField>
            <TextField name="cohort" label="Khóa" type="number" margin="normal"
                       value={form.cohort} onChange={handleChange} sx={{ width: 120, flexShrink: 0 }}
                       slotProps={{
                         htmlInput: { min: 1, max: 99 },
                         input: { startAdornment: <InputAdornment position="start">K</InputAdornment> },
                       }} />
          </Stack>
          <PasswordField name="password" label="Mật khẩu" autoComplete="new-password" fullWidth margin="normal"
                         value={form.password} onChange={handleChange} required
                         slotProps={{ htmlInput: { minLength: 8, maxLength: 72, enterKeyHint: 'next' } }}
                         helperText="Ít nhất 8 ký tự" />
          <PasswordField name="confirmPassword" label="Xác nhận mật khẩu" autoComplete="new-password" fullWidth margin="normal"
                         value={form.confirmPassword} onChange={handleChange} required
                         slotProps={{ htmlInput: { minLength: 8, maxLength: 72, enterKeyHint: 'done' } }} />
          <Button type="submit" variant="contained" size="large" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang đăng ký...' : 'Đăng ký'}
          </Button>
        </Box>
    </AuthLayout>
  );
}