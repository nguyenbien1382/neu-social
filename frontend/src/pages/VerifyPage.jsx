import { useEffect, useState } from 'react';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import { Alert, Box, Button, Container, Link, Paper, TextField, Typography } from '@mui/material';
import { authApi } from '../api/authApi';
import { getErrorMessage } from '../utils/errors';

const RESEND_SECONDS = 60;

export default function VerifyPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [email, setEmail] = useState(searchParams.get('email') ?? '');
  const [code, setCode] = useState('');
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [cooldown, setCooldown] = useState(0);

  // Count down one second at a time while cooldown > 0
  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(timer);
  }, [cooldown]);

  const handleCodeChange = (e) => {
    // Digits only, at most 6
    setCode(e.target.value.replace(/\D/g, '').slice(0, 6));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setInfo('');

    if (code.length !== 6) {
      setError('Mã xác thực gồm 6 chữ số');
      return;
    }

    setSubmitting(true);
    try {
      await authApi.verify({ email: email.trim(), code });
      navigate('/login', { state: { message: 'Kích hoạt thành công, hãy đăng nhập' } });
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleResend = async () => {
    setError('');
    setInfo('');
    if (!email.trim()) {
      setError('Vui lòng nhập email');
      return;
    }
    try {
      await authApi.resendCode(email.trim());
      setInfo('Đã gửi mã mới, vui lòng kiểm tra email');
      setCooldown(RESEND_SECONDS);
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  return (
    <Container maxWidth="xs" sx={{ mt: 10 }}>
      <Paper sx={{ p: 4 }}>
        <Typography variant="h5" sx={{ mb: 1 }}>Kích hoạt tài khoản</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          {email
            ? <>Mã xác thực đã được gửi tới <b>{email}</b>. Mã có hiệu lực trong 15 phút.</>
            : 'Nhập email đã đăng ký và mã xác thực được gửi tới email đó.'}
        </Typography>

        {info && <Alert severity="success" sx={{ mb: 2 }}>{info}</Alert>}
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField label="Email" type="email" fullWidth margin="normal"
                     value={email} onChange={(e) => setEmail(e.target.value)} required />
          <TextField label="Mã xác thực" fullWidth margin="normal"
                     value={code} onChange={handleCodeChange} required
                     slotProps={{ htmlInput: { inputMode: 'numeric', maxLength: 6 } }} />
          <Button type="submit" variant="contained" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang xác thực...' : 'Xác thực'}
          </Button>
        </Box>

        <Button fullWidth sx={{ mt: 1 }} onClick={handleResend} disabled={cooldown > 0}>
          {cooldown > 0 ? `Gửi lại mã sau ${cooldown}s` : 'Gửi lại mã'}
        </Button>

        <Box sx={{ mt: 2, textAlign: 'center' }}>
          <Link component={RouterLink} to="/login">Quay lại đăng nhập</Link>
        </Box>
      </Paper>
    </Container>
  );
}