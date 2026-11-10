import { useState } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
import { Alert, Box, Button, Container, Link, Paper, TextField, Typography } from '@mui/material';
import { authApi } from '../api/authApi';
import { getErrorMessage } from '../utils/errors';

export default function RegisterPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({
    email: '',
    fullName: '',
    studentCode: '',
    password: '',
    confirmPassword: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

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
    <Container maxWidth="xs" sx={{ mt: 8, mb: 4 }}>
      <Paper sx={{ p: 4 }}>
        <Typography variant="h5" sx={{ mb: 2 }}>Tạo tài khoản</Typography>

        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField name="email" label="Email" type="email" fullWidth margin="normal"
                     value={form.email} onChange={handleChange} required />
          <TextField name="fullName" label="Họ và tên" fullWidth margin="normal"
                     value={form.fullName} onChange={handleChange} required />
          <TextField name="studentCode" label="Mã sinh viên (không bắt buộc)" fullWidth margin="normal"
                     value={form.studentCode} onChange={handleChange} />
          <TextField name="password" label="Mật khẩu" type="password" fullWidth margin="normal"
                     value={form.password} onChange={handleChange} required
                     helperText="Ít nhất 8 ký tự" />
          <TextField name="confirmPassword" label="Xác nhận mật khẩu" type="password" fullWidth margin="normal"
                     value={form.confirmPassword} onChange={handleChange} required />
          <Button type="submit" variant="contained" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang đăng ký...' : 'Đăng ký'}
          </Button>
        </Box>

        <Box sx={{ mt: 2, textAlign: 'center' }}>
          Đã có tài khoản?{' '}
          <Link component={RouterLink} to="/login">Đăng nhập</Link>
        </Box>
      </Paper>
    </Container>
  );
}