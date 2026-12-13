import { useState } from 'react';
import {
  Alert, Box, Button, Checkbox, Dialog, DialogActions, DialogContent, DialogTitle, Divider,
  FormControlLabel, Link, Paper, Radio, RadioGroup, TextField, Typography,
} from '@mui/material';
import { useHandleReport } from '../../hooks/useAdmin';
import { stripMarkup } from '../../utils/richText';
import { getErrorMessage } from '../../utils/errors';
import { REASON_LABEL, STATE_LABEL, TARGET_LABEL, targetLink } from '../../utils/adminLabels';

const MEASURES = [
  { value: 'HIDE_CONTENT', label: 'Ẩn nội dung', types: ['POST', 'COMMENT', 'MESSAGE'] },
  { value: 'LOCK_GROUP', label: 'Khóa nhóm', types: ['GROUP'] },
  { value: 'WARN_USER', label: 'Cảnh cáo người vi phạm' },
  { value: 'SUSPEND_ACCOUNT', label: 'Tạm khóa tài khoản người vi phạm' },
  { value: 'LOCK_ACCOUNT', label: 'Khóa vĩnh viễn tài khoản người vi phạm' },
];

// A suspension and a permanent lock can't be chosen together: picking one drops the other
const EXCLUSIVE = { SUSPEND_ACCOUNT: 'LOCK_ACCOUNT', LOCK_ACCOUNT: 'SUSPEND_ACCOUNT' };

export default function HandleReportDialog({ report, onClose }) {
  const handle = useHandleReport();
  const [decision, setDecision] = useState('RESOLVE');
  const [measures, setMeasures] = useState([]);
  const [note, setNote] = useState('');
  const [suspendDays, setSuspendDays] = useState('7');

  if (!report) return null;

  const pending = report.status === 'PENDING';
  const link = targetLink(report.targetType, report.linkId);
  const options = MEASURES.filter((m) => !m.types || m.types.includes(report.targetType));
  const toggle = (value) =>
    setMeasures((list) => (list.includes(value)
      ? list.filter((v) => v !== value)
      : [...list.filter((v) => v !== EXCLUSIVE[value]), value]));

  const close = () => {
    setDecision('RESOLVE');
    setMeasures([]);
    setNote('');
    setSuspendDays('7');
    handle.reset();
    onClose();
  };

  const suspending = decision === 'RESOLVE' && measures.includes('SUSPEND_ACCOUNT');
  const days = Number(suspendDays);
  const daysInvalid = suspending && !(Number.isInteger(days) && days >= 1 && days <= 365);
  const invalid = decision === 'RESOLVE' && (measures.length === 0 || !note.trim() || daysInvalid);

  const submit = () =>
    handle.mutate(
      {
        id: report.id,
        body: {
          decision,
          measures: decision === 'RESOLVE' ? measures : [],
          note,
          suspendDays: suspending ? days : null,
        },
      },
      { onSuccess: close },
    );

  return (
    <Dialog open onClose={handle.isPending ? undefined : close} fullWidth maxWidth="sm">
      <DialogTitle>Báo cáo #{report.id}: {TARGET_LABEL[report.targetType]}</DialogTitle>
      <DialogContent>
        <Typography variant="body2">
          <b>Người báo cáo:</b> {report.reporter?.fullName ?? 'Không rõ'} ·{' '}
          {new Date(report.createdAt).toLocaleString('vi-VN')}
        </Typography>
        <Typography variant="body2"><b>Lý do:</b> {REASON_LABEL[report.reason]}</Typography>
        {report.description && <Typography variant="body2"><b>Mô tả:</b> {report.description}</Typography>}
        <Typography variant="body2">
          <b>Người bị báo cáo:</b> {report.accused?.fullName ?? 'Không rõ'}
        </Typography>

        <Paper variant="outlined" sx={{ p: 1.5, my: 1.5, bgcolor: 'surface.muted' }}>
          <Typography variant="caption" color="text.secondary">
            Nội dung bị báo cáo · {STATE_LABEL[report.targetState] ?? report.targetState}
            {report.pendingOnTarget > 1 && ` · ${report.pendingOnTarget} báo cáo đang chờ`}
          </Typography>
          <Typography sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'break-word' }}>{stripMarkup(report.preview)}</Typography>
          {link && <Link href={link} target="_blank" rel="noreferrer">Mở trong trang mới</Link>}
        </Paper>

        {!pending ? (
          <Alert severity="info">
            {report.status === 'RESOLVED' ? 'Đã xử lý' : 'Đã bác bỏ'} bởi {report.handler?.fullName}
            {' '}lúc {new Date(report.handledAt).toLocaleString('vi-VN')}.
            {report.note && ` Ghi chú: ${report.note}`}
          </Alert>
        ) : (
          <>
            <Divider sx={{ mb: 1 }} />
            {handle.isError && <Alert severity="error" sx={{ mb: 1 }}>{getErrorMessage(handle.error)}</Alert>}
            <RadioGroup row value={decision} onChange={(e) => setDecision(e.target.value)}>
              <FormControlLabel value="RESOLVE" control={<Radio />} label="Có vi phạm" />
              <FormControlLabel value="REJECT" control={<Radio />} label="Không vi phạm" />
            </RadioGroup>

            {decision === 'RESOLVE' && (
              <Box sx={{ display: 'flex', flexDirection: 'column' }}>
                {options.map((m) => (
                  <FormControlLabel key={m.value} label={m.label}
                                    control={<Checkbox checked={measures.includes(m.value)}
                                                       onChange={() => toggle(m.value)} />} />
                ))}
                {suspending && (
                  <TextField type="number" size="small" label="Số ngày tạm khóa" value={suspendDays}
                             onChange={(e) => setSuspendDays(e.target.value)} error={daysInvalid}
                             helperText={daysInvalid ? 'Từ 1 đến 365 ngày' : 'Tài khoản tự mở khóa khi hết hạn'}
                             slotProps={{ htmlInput: { min: 1, max: 365 } }} sx={{ ml: 4, mt: 0.5, maxWidth: 220 }} />
                )}
              </Box>
            )}

            <TextField
              fullWidth multiline minRows={2} sx={{ mt: 1 }}
              label={decision === 'RESOLVE' ? 'Lý do xử lý (gửi cho người vi phạm)' : 'Ghi chú (không bắt buộc)'}
              value={note} onChange={(e) => setNote(e.target.value)} slotProps={{ htmlInput: { maxLength: 500 } }}
            />
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={close} disabled={handle.isPending}>Đóng</Button>
        {pending && (
          <Button variant="contained" disabled={invalid || handle.isPending} onClick={submit}>
            Xác nhận
          </Button>
        )}
      </DialogActions>
    </Dialog>
  );
}
