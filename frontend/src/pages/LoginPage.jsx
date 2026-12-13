import { useState } from 'react';
import { Link as RouterLink, useLocation, useNavigate } from 'react-router-dom';
import { Alert, Box, Button, Link, TextField } from '@mui/material';
import AuthLayout from '../layouts/AuthLayout';
import PasswordField from '../components/ui/PasswordField';
import { useAuth } from '../context/AuthContext';
import { getErrorMessage } from '../utils/errors';

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const successMessage = location.state?.message;   // e.g. after activation or reset

  const handleChange = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    const email = form.email.trim();
    const from = location.state?.from;
    const target = from?.pathname?.startsWith('/') && !from.pathname.startsWith('//')
      ? `${from.pathname}${from.search ?? ''}${from.hash ?? ''}`
      : '/';
    try {
      await login(email, form.password);
      navigate(target, { replace: true });
    } catch (err) {
      const message = getErrorMessage(err);
      if (message === 'ACCOUNT_NOT_ACTIVATED') {
        navigate(`/verify?email=${encodeURIComponent(email)}`);
      } else {
        setError(message);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout
      title="Chào mừng trở lại"
      subtitle="Đăng nhập để tiếp tục học tập và kết nối cùng bạn bè."
      footer={<>Chưa có tài khoản? <Link component={RouterLink} to="/register">Tạo tài khoản</Link></>}
    >

        {successMessage && !error && <Alert severity="success" sx={{ mb: 2 }}>{successMessage}</Alert>}
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField name="email" label="Email" type="email" autoComplete="username" fullWidth margin="normal"
                     value={form.email} onChange={handleChange} required
                     slotProps={{ htmlInput: { spellCheck: false, enterKeyHint: 'next' } }} />
          <PasswordField name="password" label="Mật khẩu" autoComplete="current-password" fullWidth margin="normal"
                         value={form.password} onChange={handleChange} required
                         slotProps={{ htmlInput: { enterKeyHint: 'done' } }} />
          <Box sx={{ textAlign: 'right', mt: 0.5 }}>
            <Link component={RouterLink} to="/forgot-password" variant="body2">Quên mật khẩu?</Link>
          </Box>
          <Button type="submit" variant="contained" size="large" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
          </Button>
        </Box>
    </AuthLayout>
  );
}