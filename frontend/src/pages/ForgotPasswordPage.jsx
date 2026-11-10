import { useState } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
import { Alert, Box, Button, Container, Link, Paper, TextField, Typography } from '@mui/material';
import { authApi } from '../api/authApi';
import { getErrorMessage } from '../utils/errors';

export default function ForgotPasswordPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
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
    <Container maxWidth="xs" sx={{ mt: 10 }}>
      <Paper sx={{ p: 4 }}>
        <Typography variant="h5" sx={{ mb: 1 }}>Quên mật khẩu</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          Nhập email đã đăng ký, hệ thống sẽ gửi mã để đặt lại mật khẩu.
        </Typography>

        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField label="Email" type="email" fullWidth margin="normal"
                     value={email} onChange={(e) => setEmail(e.target.value)} required />
          <Button type="submit" variant="contained" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang gửi...' : 'Gửi mã'}
          </Button>
        </Box>

        <Box sx={{ mt: 2, textAlign: 'center' }}>
          <Link component={RouterLink} to="/login">Quay lại đăng nhập</Link>
        </Box>
      </Paper>
    </Container>
  );
}