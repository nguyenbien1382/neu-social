import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle,
  Stack, Typography,
} from '@mui/material';
import { reportApi } from '../../api/reportApi';
import { ErrorState, LoadingState } from '../ui/States';
import { REPORT_STATUS_LABEL, STATE_LABEL, TARGET_LABEL } from '../../utils/adminLabels';
import { formatRelative } from '../../utils/time';
import { stripMarkup } from '../../utils/richText';

// Page the reporter can still open, from the backend's linkType / linkId (null when they can't)
const OPEN = {
  POST: (id) => `/posts/${id}`,
  GROUP: (id) => `/groups/${id}`,
  USER: (id) => `/users/${id}`,
};
const OPEN_LABEL = {
  POST: 'Xem bài viết', COMMENT: 'Xem bài viết chứa bình luận', GROUP: 'Mở nhóm', USER: 'Xem trang cá nhân',
};

/**
 * Read-only look at what the user reported. The backend serves it even when the content was hidden
 * or locked, which the normal post / group pages no longer allow. When the reporter can still open
 * the content, the backend also sends where (checked on every request, never stored in the notification).
 */
export default function ReportedContentDialog({ reportId, onClose }) {
  const navigate = useNavigate();
  const { data, isLoading, error } = useQuery({
    queryKey: ['report-content', reportId],
    queryFn: () => reportApi.content(reportId),
    enabled: reportId != null,
  });

  const link = data?.linkId != null && OPEN[data.linkType] ? OPEN[data.linkType](data.linkId) : null;

  return (
    <Dialog open={reportId != null} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>
        Nội dung bạn đã báo cáo{data ? `: ${TARGET_LABEL[data.targetType]}` : ''}
      </DialogTitle>
      <DialogContent>
        {isLoading && <LoadingState compact />}
        {error && <ErrorState compact error={error} />}
        {data && (
          <Stack spacing={1.5}>
            <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap" useFlexGap>
              <Chip size="small" label={`Báo cáo: ${REPORT_STATUS_LABEL[data.reportStatus] ?? data.reportStatus}`} />
              <Chip size="small" variant="outlined" label={STATE_LABEL[data.state] ?? data.state} />
              <Typography variant="caption" color="text.secondary">
                Báo cáo {formatRelative(data.reportedAt)}
              </Typography>
            </Stack>
            <Box sx={{ p: 1.5, bgcolor: 'surface.muted', borderRadius: 3, border: 1, borderColor: 'divider' }}>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'break-word' }}>
                {stripMarkup(data.preview) || '(Không có nội dung văn bản)'}
              </Typography>
            </Box>
            {!link && data.targetType !== 'MESSAGE' && (
              <Typography variant="caption" color="text.secondary">
                {data.state === 'VISIBLE' || data.state === 'ACTIVE'
                  ? 'Đây là bản lưu nội dung tại thời điểm bạn gửi báo cáo.'
                  : 'Nội dung này không còn mở được, bạn chỉ có thể xem lại phần đã báo cáo.'}
              </Typography>
            )}
          </Stack>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Đóng</Button>
        {link && (
          <Button variant="contained" onClick={() => { onClose(); navigate(link); }}>
            {OPEN_LABEL[data.targetType] ?? 'Mở'}
          </Button>
        )}
      </DialogActions>
    </Dialog>
  );
}
