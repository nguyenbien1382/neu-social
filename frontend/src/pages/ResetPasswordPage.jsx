import { useState } from 'react';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import { Alert, Box, Button, Container, Link, Paper, TextField, Typography } from '@mui/material';
import { authApi } from '../api/authApi';
import { getErrorMessage } from '../utils/errors';

export default function ResetPasswordPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [form, setForm] = useState({
    email: searchParams.get('email') ?? '',
    code: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm({
      ...form,
      [name]: name === 'code' ? value.replace(/\D/g, '').slice(0, 6) : value,
    });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (form.code.length !== 6) {
      setError('Mã xác thực gồm 6 chữ số');
      return;
    }
    if (form.newPassword.length < 8) {
      setError('Mật khẩu phải có ít nhất 8 ký tự');
      return;
    }
    if (form.newPassword !== form.confirmPassword) {
      setError('Mật khẩu xác nhận không khớp');
      return;
    }

    setSubmitting(true);
    try {
      await authApi.resetPassword({
        email: form.email.trim(),
        code: form.code,
        newPassword: form.newPassword,
      });
      navigate('/login', { state: { message: 'Đặt lại mật khẩu thành công' } });
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Container maxWidth="xs" sx={{ mt: 8, mb: 4 }}>
      <Paper sx={{ p: 4 }}>
        <Typography variant="h5" sx={{ mb: 2 }}>Đặt lại mật khẩu</Typography>

        <Alert severity="info" sx={{ mb: 2 }}>
          Nếu email tồn tại, mã đã được gửi. Mã có hiệu lực trong 15 phút.
        </Alert>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField name="email" label="Email" type="email" fullWidth margin="normal"
                     value={form.email} onChange={handleChange} required />
          <TextField name="code" label="Mã xác thực" fullWidth margin="normal"
                     value={form.code} onChange={handleChange} required
                     slotProps={{ htmlInput: { inputMode: 'numeric', maxLength: 6 } }} />
          <TextField name="newPassword" label="Mật khẩu mới" type="password" fullWidth margin="normal"
                     value={form.newPassword} onChange={handleChange} required
                     helperText="Ít nhất 8 ký tự" />
          <TextField name="confirmPassword" label="Xác nhận mật khẩu mới" type="password" fullWidth margin="normal"
                     value={form.confirmPassword} onChange={handleChange} required />
          <Button type="submit" variant="contained" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang cập nhật...' : 'Đặt lại mật khẩu'}
          </Button>
        </Box>

        <Box sx={{ mt: 2, display: 'flex', justifyContent: 'space-between' }}>
          <Link component={RouterLink} to="/forgot-password">Gửi lại mã</Link>
          <Link component={RouterLink} to="/login">Quay lại đăng nhập</Link>
        </Box>
      </Paper>
    </Container>
  );
}