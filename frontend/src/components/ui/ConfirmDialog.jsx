import { Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material';

/**
 * "Are you sure?" in the app's own style, instead of the browser's window.confirm box.
 * danger = the confirm button is red (deleting, leaving, recalling). busy = the action is running.
 */
export default function ConfirmDialog({
  open, title, text, confirmLabel = 'Xác nhận', cancelLabel = 'Hủy', danger = false, busy = false,
  onConfirm, onClose,
}) {
  return (
    <Dialog open={open} onClose={busy ? undefined : onClose} fullWidth maxWidth="xs">
      <DialogTitle>{title}</DialogTitle>
      {text && <DialogContent>{text}</DialogContent>}
      <DialogActions>
        <Button onClick={onClose} disabled={busy} autoFocus={danger}>{cancelLabel}</Button>
        <Button variant="contained" color={danger ? 'error' : 'primary'} disabled={busy} onClick={onConfirm} autoFocus={!danger}>
          {confirmLabel}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
