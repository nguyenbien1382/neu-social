import { useState } from 'react';
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, InputAdornment, TextField } from '@mui/material';

const DEFAULT_DAYS = 7;

/**
 * request = { title, required, days?, hint? } or null. With `days: true` a number of days (1-365) is
 * asked too, e.g. for a temporary suspension. onSubmit(note, { days }).
 */
export default function NoteDialog({ request, onClose, onSubmit }) {
  const [note, setNote] = useState('');
  const [days, setDays] = useState(String(DEFAULT_DAYS));
  if (!request) return null;

  const close = () => { setNote(''); setDays(String(DEFAULT_DAYS)); onClose(); };
  const dayCount = Number(days);
  const daysValid = !request.days || (Number.isInteger(dayCount) && dayCount >= 1 && dayCount <= 365);

  return (
    <Dialog open onClose={close} fullWidth maxWidth="xs">
      <DialogTitle>{request.title}</DialogTitle>
      <DialogContent>
        {request.days && (
          <TextField fullWidth type="number" label="Thời gian tạm khóa" sx={{ mt: 1 }} value={days}
                     onChange={(e) => setDays(e.target.value)} error={!daysValid}
                     helperText={daysValid ? (request.hint ?? 'Tài khoản tự mở khóa khi hết hạn') : 'Từ 1 đến 365 ngày'}
                     slotProps={{
                       htmlInput: { min: 1, max: 365 },
                       input: { endAdornment: <InputAdornment position="end">ngày</InputAdornment> },
                     }} />
        )}
        <TextField
          autoFocus={!request.days} fullWidth multiline minRows={2} sx={{ mt: request.days ? 2 : 1 }}
          label={request.required ? 'Lý do (bắt buộc)' : 'Ghi chú (không bắt buộc)'}
          value={note} onChange={(e) => setNote(e.target.value)} inputProps={{ maxLength: 500 }}
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={close}>Hủy</Button>
        <Button variant="contained" disabled={(request.required && !note.trim()) || !daysValid}
                onClick={() => {
                  onSubmit(note, request.days ? { days: dayCount } : {});
                  setNote('');
                  setDays(String(DEFAULT_DAYS));
                }}>
          Xác nhận
        </Button>
      </DialogActions>
    </Dialog>
  );
}
