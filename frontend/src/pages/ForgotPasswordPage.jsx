import { useState } from 'react';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import { Alert, Box, Button, Link, TextField } from '@mui/material';
import AuthLayout from '../layouts/AuthLayout';
import { authApi } from '../api/authApi';
import { getErrorMessage } from '../utils/errors';

export default function ForgotPasswordPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [email, setEmail] = useState(() => searchParams.get('email') ?? '');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const trimmed = email.trim();

    setSubmitting(true);
    try {
      await authApi.forgotPassword(trimmed);
      navigate(`/reset-password?email=${encodeURIComponent(trimmed)}`);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout
      title="Quên mật khẩu"
      subtitle="Nhập email đã đăng ký, hệ thống sẽ gửi mã để đặt lại mật khẩu."
      footer={<Link component={RouterLink} to="/login">Quay lại đăng nhập</Link>}
    >

        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField name="email" label="Email" type="email" autoComplete="username" fullWidth margin="normal"
                     value={email} onChange={(e) => setEmail(e.target.value)} required
                     slotProps={{ htmlInput: { spellCheck: false, enterKeyHint: 'send' } }} />
          <Button type="submit" variant="contained" size="large" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang gửi...' : 'Gửi mã'}
          </Button>
        </Box>
    </AuthLayout>
  );
}