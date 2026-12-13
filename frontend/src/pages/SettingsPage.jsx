import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel, Paper, Stack, Switch,
  Tab, Tabs, Typography,
} from '@mui/material';
import { useMutation } from '@tanstack/react-query';
import { authApi } from '../api/authApi';
import { useAuth } from '../context/AuthContext';
import { useNotificationSettings, useUpdateNotificationSettings } from '../hooks/useNotifications';
import { getErrorMessage } from '../utils/errors';
import PageHeader from '../components/ui/PageHeader';
import PasswordField from '../components/ui/PasswordField';
import { ErrorState, LoadingState } from '../components/ui/States';

const SECTIONS = [['password', 'Mật khẩu'], ['notifications', 'Thông báo'], ['account', 'Tài khoản']];

export default function SettingsPage() {
  const [params, setParams] = useSearchParams();
  const section = SECTIONS.some(([k]) => k === params.get('section')) ? params.get('section') : 'password';

  return (
    <Box sx={{ maxWidth: 680, mx: 'auto' }}>
      <PageHeader title="Cài đặt" subtitle="Mật khẩu, thông báo và tài khoản của bạn." />
      <Paper sx={{ overflow: 'hidden' }}>
        <Tabs value={section} onChange={(_, v) => setParams({ section: v }, { replace: true })}
              variant="scrollable" allowScrollButtonsMobile aria-label="Mục cài đặt"
              sx={{ px: { xs: 0.5, sm: 1 }, borderBottom: 1, borderColor: 'divider' }}>
          {SECTIONS.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
        </Tabs>
        <Box sx={{ p: { xs: 2, sm: 3 } }}>
          {section === 'password' && <PasswordSection />}
          {section === 'notifications' && <NotificationSection />}
          {section === 'account' && <DeleteAccountSection />}
        </Box>
      </Paper>
    </Box>
  );
}

// ---------- change password ----------

const EMPTY = { currentPassword: '', newPassword: '', confirm: '' };

function PasswordSection() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const change = useMutation({ mutationFn: authApi.changePassword });

  const set = (e) => setForm((f) => ({ ...f, [e.target.name]: e.target.value }));

  const submit = (e) => {
    e.preventDefault();
    setError('');
    if (form.newPassword.length < 8 || form.newPassword.length > 72) return setError('Mật khẩu mới phải có từ 8 đến 72 ký tự');
    if (form.newPassword !== form.confirm) return setError('Mật khẩu xác nhận không khớp');
    if (form.newPassword === form.currentPassword) return setError('Mật khẩu mới phải khác mật khẩu hiện tại');
    change.mutate({ currentPassword: form.currentPassword, newPassword: form.newPassword }, {
      onSuccess: () => {
        // Changing the password revokes all existing tokens on the server, so sign out cleanly
        logout();
        navigate('/login', { replace: true, state: { message: 'Đổi mật khẩu thành công, vui lòng đăng nhập lại.' } });
      },
      onError: (err) => setError(getErrorMessage(err)),
    });
    return undefined;
  };

  return (
    <Box component="form" onSubmit={submit} sx={{ maxWidth: 420 }}>
      <Typography variant="subtitle1" component="h2">Đổi mật khẩu</Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
        Sau khi đổi mật khẩu, bạn sẽ cần đăng nhập lại trên tất cả thiết bị.
      </Typography>
      {error && <Alert severity="error" sx={{ mt: 1.5 }}>{error}</Alert>}
      <PasswordField name="currentPassword" label="Mật khẩu hiện tại" autoComplete="current-password"
                     fullWidth margin="normal" required value={form.currentPassword} onChange={set}
                     slotProps={{ htmlInput: { enterKeyHint: 'next' } }} />
      <PasswordField name="newPassword" label="Mật khẩu mới" autoComplete="new-password"
                     fullWidth margin="normal" required value={form.newPassword} onChange={set}
                     helperText="Từ 8 đến 72 ký tự"
                     slotProps={{ htmlInput: { minLength: 8, maxLength: 72, enterKeyHint: 'next' } }} />
      <PasswordField name="confirm" label="Nhập lại mật khẩu mới" autoComplete="new-password"
                     fullWidth margin="normal" required value={form.confirm} onChange={set}
                     slotProps={{ htmlInput: { minLength: 8, maxLength: 72, enterKeyHint: 'done' } }} />
      <Button type="submit" variant="contained" sx={{ mt: 1.5 }} disabled={change.isPending}>
        {change.isPending ? 'Đang lưu...' : 'Đổi mật khẩu'}
      </Button>
    </Box>
  );
}

// ---------- notification settings ----------

const TYPE_LABEL = {
  FRIEND_REQUEST: ['Lời mời kết bạn', 'Khi có người gửi lời mời kết bạn'],
  FRIEND_ACCEPTED: ['Chấp nhận kết bạn', 'Khi lời mời của bạn được chấp nhận'],
  FOLLOW: ['Người theo dõi mới', 'Khi có người theo dõi bạn'],
  LIKE: ['Lượt thích', 'Khi có người thích bài viết hoặc bình luận của bạn'],
  COMMENT: ['Bình luận', 'Khi có người bình luận bài viết của bạn'],
  REPLY: ['Phản hồi', 'Khi có người trả lời bình luận của bạn'],
  SHARE: ['Chia sẻ', 'Khi có người chia sẻ bài viết của bạn'],
  MENTION: ['Nhắc đến bạn', 'Khi có người nhắc tên bạn trong bài viết hoặc bình luận'],
  ANSWER_ACCEPTED: ['Câu trả lời được chọn', 'Khi câu trả lời của bạn được chọn là hay nhất'],
  GROUP: ['Nhóm học tập', 'Lời mời, yêu cầu tham gia, hạn nộp và thay đổi trong nhóm'],
};

function NotificationSection() {
  const { data, isLoading, isError, error, refetch } = useNotificationSettings();
  const update = useUpdateNotificationSettings();

  return (
    <>
      <Typography variant="subtitle1" component="h2">Nhận thông báo khi</Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
        Tắt một loại để không nhận thông báo đó nữa. Cảnh báo từ quản trị viên luôn được gửi.
      </Typography>
      {update.isError && <Alert severity="error" sx={{ mb: 1.5 }}>{getErrorMessage(update.error)}</Alert>}
      {isLoading && <LoadingState compact />}
      {isError && <ErrorState compact error={error} onRetry={refetch} />}
      <Stack>
        {data?.map(({ type, enabled }) => {
          const [label, hint] = TYPE_LABEL[type] ?? [type, null];
          return (
            <FormControlLabel key={type} labelPlacement="start"
                              sx={{ mx: 0, py: 1, justifyContent: 'space-between', gap: 2,
                                    '& + &': { borderTop: 1, borderColor: 'divider' } }}
                              control={<Switch checked={enabled}
                                               onChange={(e) => update.mutate([{ type, enabled: e.target.checked }])} />}
                              label={(
                                <Box>
                                  <Typography variant="body2" sx={{ fontWeight: 600 }}>{label}</Typography>
                                  {hint && <Typography variant="caption" color="text.secondary">{hint}</Typography>}
                                </Box>
                              )} />
          );
        })}
      </Stack>
    </>
  );
}

// ---------- delete account ----------

function DeleteAccountSection() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [password, setPassword] = useState('');
  const remove = useMutation({ mutationFn: authApi.deleteAccount });

  const close = () => { setOpen(false); setPassword(''); remove.reset(); };

  const submit = (e) => {
    e.preventDefault();
    if (!password || remove.isPending) return;
    remove.mutate(password, {
      onSuccess: () => {
        logout();
        navigate('/login', { replace: true, state: { message: 'Tài khoản của bạn đã được xóa.' } });
      },
    });
  };

  return (
    <>
      <Typography variant="subtitle1" component="h2" color="error">Xóa tài khoản</Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5, mb: 2 }}>
        Tài khoản sẽ bị xóa vĩnh viễn và bạn không thể đăng nhập lại. Nếu bạn đang quản trị nhóm còn thành viên,
        hãy chuyển quyền quản trị cho người khác trước.
      </Typography>
      <Button variant="outlined" color="error" onClick={() => setOpen(true)}>Xóa tài khoản của tôi</Button>

      <Dialog open={open} onClose={remove.isPending ? undefined : close} fullWidth maxWidth="xs"
              slotProps={{ paper: { component: 'form', onSubmit: submit } }}>
        <DialogTitle>Xóa tài khoản?</DialogTitle>
        <DialogContent>
          <Typography variant="body2" sx={{ mb: 1 }}>Nhập mật khẩu để xác nhận. Không thể hoàn tác.</Typography>
          {/* 409 lists the groups that still need a new owner */}
          {remove.isError && <Alert severity="error" sx={{ mb: 1 }}>{getErrorMessage(remove.error)}</Alert>}
          <PasswordField autoFocus fullWidth name="password" label="Mật khẩu" autoComplete="current-password"
                         required value={password} onChange={(e) => setPassword(e.target.value)}
                         slotProps={{ htmlInput: { enterKeyHint: 'done' } }} />
        </DialogContent>
        <DialogActions>
          <Button type="button" onClick={close} disabled={remove.isPending}>Hủy</Button>
          <Button type="submit" variant="contained" color="error" disabled={!password || remove.isPending}>
            {remove.isPending ? 'Đang xóa...' : 'Xóa vĩnh viễn'}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
