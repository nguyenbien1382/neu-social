import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle,
  FormControlLabel, Radio, RadioGroup, TextField,
} from '@mui/material';
import { reportApi } from '../../api/reportApi';
import { getErrorMessage } from '../../utils/errors';
import { REASON_LABEL, TARGET_LABEL } from '../../utils/adminLabels';

export default function ReportDialog({ open, onClose, targetType, targetId }) {
  const [reason, setReason] = useState('SPAM');
  const [description, setDescription] = useState('');
  const report = useMutation({ mutationFn: (body) => reportApi.create(body) });

  const close = () => {
    setReason('SPAM');
    setDescription('');
    report.reset();
    onClose();
  };

  const needsDescription = reason === 'OTHER' && !description.trim();

  return (
    <Dialog open={open} onClose={report.isPending ? undefined : close} fullWidth maxWidth="xs">
      <DialogTitle>Báo cáo {TARGET_LABEL[targetType]?.toLowerCase()}</DialogTitle>
      <DialogContent>
        {report.isSuccess ? (
          <Alert severity="success">
            Đã gửi báo cáo. Bạn sẽ nhận được thông báo khi quản trị viên xử lý.
          </Alert>
        ) : (
          <>
            {report.isError && <Alert severity="error" sx={{ mb: 1 }}>{getErrorMessage(report.error)}</Alert>}
            <RadioGroup value={reason} onChange={(e) => setReason(e.target.value)}>
              {Object.entries(REASON_LABEL).map(([value, label]) => (
                <FormControlLabel key={value} value={value} control={<Radio size="small" />} label={label} />
              ))}
            </RadioGroup>
            <TextField
              fullWidth multiline minRows={3} sx={{ mt: 1 }}
              label={reason === 'OTHER' ? 'Mô tả (bắt buộc)' : 'Mô tả thêm (không bắt buộc)'}
              value={description} onChange={(e) => setDescription(e.target.value)}
              slotProps={{ htmlInput: { maxLength: 1000 } }}
            />
          </>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={close} disabled={report.isPending}>{report.isSuccess ? 'Đóng' : 'Hủy'}</Button>
        {!report.isSuccess && (
          <Button variant="contained" color="error" disabled={needsDescription || report.isPending}
                  onClick={() => report.mutate({ targetType, targetId, reason, description })}>
            Gửi báo cáo
          </Button>
        )}
      </DialogActions>
    </Dialog>
  );
}
