import { useState } from 'react';
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, TextField } from '@mui/material';

/** request = { title, required } or null. onSubmit receives the note. */
export default function NoteDialog({ request, onClose, onSubmit }) {
  const [note, setNote] = useState('');
  if (!request) return null;

  const close = () => { setNote(''); onClose(); };

  return (
    <Dialog open onClose={close} fullWidth maxWidth="xs">
      <DialogTitle>{request.title}</DialogTitle>
      <DialogContent>
        <TextField
          autoFocus fullWidth multiline minRows={2} sx={{ mt: 1 }}
          label={request.required ? 'Lý do (bắt buộc)' : 'Ghi chú (không bắt buộc)'}
          value={note} onChange={(e) => setNote(e.target.value)} inputProps={{ maxLength: 500 }}
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={close}>Hủy</Button>
        <Button variant="contained" disabled={request.required && !note.trim()}
                onClick={() => { onSubmit(note); setNote(''); }}>
          Xác nhận
        </Button>
      </DialogActions>
    </Dialog>
  );
}
