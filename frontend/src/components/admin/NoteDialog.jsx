import { useState } from 'react';
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, InputAdornment, TextField } from '@mui/material';

const DEFAULT_DAYS = 7;

/**
 * request = { title, required, days?, hint? } or null. With `days: true` a number of days (1-365) is
 * asked too, e.g. for a temporary suspension. onSubmit(note, { days }).
 */
export default function NoteDialog({ request, busy = false, onClose, onSubmit }) {
  const [note, setNote] = useState('');
  const [days, setDays] = useState(String(DEFAULT_DAYS));
  if (!request) return null;

  const close = () => {
    if (busy) return;
    setNote('');
    setDays(String(DEFAULT_DAYS));
    onClose();
  };
  const dayCount = Number(days);
  const daysValid = !request.days || (Number.isInteger(dayCount) && dayCount >= 1 && dayCount <= 365);

  return (
    <Dialog open onClose={close} fullWidth maxWidth="xs">
      <DialogTitle>{request.title}</DialogTitle>
      <DialogContent>
        {request.days && (
          <TextField fullWidth type="number" label="Thời gian tạm khóa" sx={{ mt: 1 }} value={days}
                     disabled={busy} onChange={(e) => setDays(e.target.value)} error={!daysValid}
                     helperText={daysValid ? (request.hint ?? 'Tài khoản tự mở khóa khi hết hạn') : 'Từ 1 đến 365 ngày'}
                     slotProps={{
                       htmlInput: { min: 1, max: 365 },
                       input: { endAdornment: <InputAdornment position="end">ngày</InputAdornment> },
                     }} />
        )}
        <TextField
          autoFocus={!request.days} fullWidth multiline minRows={2} sx={{ mt: request.days ? 2 : 1 }}
          disabled={busy}
          label={request.required ? 'Lý do (bắt buộc)' : 'Ghi chú (không bắt buộc)'}
          value={note} onChange={(e) => setNote(e.target.value)} slotProps={{ htmlInput: { maxLength: 500 } }}
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={close} disabled={busy}>Hủy</Button>
        <Button variant="contained" disabled={busy || (request.required && !note.trim()) || !daysValid}
                onClick={() => {
                  onSubmit(note, request.days ? { days: dayCount } : {});
                  setNote('');
                  setDays(String(DEFAULT_DAYS));
                }}>
          {busy ? 'Đang xử lý...' : 'Xác nhận'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
