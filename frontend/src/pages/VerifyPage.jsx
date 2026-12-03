import { useEffect, useState } from 'react';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import { Alert, Box, Button, Link, TextField } from '@mui/material';
import AuthLayout from '../layouts/AuthLayout';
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
  const [resending, setResending] = useState(false);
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
    if (resending || cooldown > 0) return;
    setError('');
    setInfo('');
    if (!email.trim()) {
      setError('Vui lòng nhập email');
      return;
    }
    setResending(true);
    try {
      await authApi.resendCode(email.trim());
      setInfo('Đã gửi mã mới, vui lòng kiểm tra email');
      setCooldown(RESEND_SECONDS);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setResending(false);
    }
  };

  return (
    <AuthLayout
      title="Kích hoạt tài khoản"
      subtitle={email
        ? <>Mã xác thực đã được gửi tới <b>{email}</b>. Mã có hiệu lực trong 15 phút.</>
        : 'Nhập email đã đăng ký và mã xác thực được gửi tới email đó.'}
      footer={<Link component={RouterLink} to="/login">Quay lại đăng nhập</Link>}
    >

        {info && <Alert severity="success" sx={{ mb: 2 }}>{info}</Alert>}
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

        <Box component="form" onSubmit={handleSubmit}>
          <TextField name="email" label="Email" type="email" autoComplete="email" fullWidth margin="normal"
                     value={email} onChange={(e) => setEmail(e.target.value)} required
                     slotProps={{ htmlInput: { spellCheck: false, enterKeyHint: 'next' } }} />
          <TextField name="code" label="Mã xác thực" autoComplete="one-time-code" fullWidth margin="normal"
                     value={code} onChange={handleCodeChange} required
                     slotProps={{ htmlInput: { inputMode: 'numeric', pattern: '\\d{6}', maxLength: 6, spellCheck: false, enterKeyHint: 'done' } }} />
          <Button type="submit" variant="contained" size="large" fullWidth sx={{ mt: 2 }} disabled={submitting}>
            {submitting ? 'Đang xác thực...' : 'Xác thực'}
          </Button>
        </Box>

        <Button fullWidth sx={{ mt: 1 }} onClick={handleResend} disabled={resending || cooldown > 0}>
          {resending ? 'Đang gửi lại...' : cooldown > 0 ? `Gửi lại mã sau ${cooldown}s` : 'Gửi lại mã'}
        </Button>
    </AuthLayout>
  );
}