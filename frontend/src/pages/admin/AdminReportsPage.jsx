import { useState } from 'react';
import {
  Box, Button, Chip, MenuItem, Pagination, Paper, Stack, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import { ShieldCheck } from 'lucide-react';
import { useAdminList } from '../../hooks/useAdmin';
import { stripMarkup } from '../../utils/richText';
import { REASON_LABEL, REPORT_STATUS_LABEL, TARGET_LABEL } from '../../utils/adminLabels';
import HandleReportDialog from '../../components/admin/HandleReportDialog';
import PageHeader from '../../components/ui/PageHeader';
import { EmptyState } from '../../components/ui/States';

export default function AdminReportsPage() {
  const [status, setStatus] = useState('PENDING');
  const [targetType, setTargetType] = useState('');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState(null);

  const params = { status, ...(targetType && { targetType }) };
  const { data, isLoading } = useAdminList('reports', params, page);
  const items = data?.items ?? [];

  return (
    <>
      <PageHeader title="Báo cáo vi phạm" subtitle="Xem xét nội dung bị báo cáo và quyết định hình thức xử lý." sx={{ mb: 1.5 }} />
      <Stack direction="row" useFlexGap
             sx={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 1.5, mb: 2 }}>
        <Tabs value={status} onChange={(_, v) => { setStatus(v); setPage(0); }} variant="scrollable"
              allowScrollButtonsMobile sx={{ minWidth: 0 }}>
          {Object.entries(REPORT_STATUS_LABEL).map(([value, label]) => (
            <Tab key={value} value={value} label={label} />
          ))}
        </Tabs>
        <TextField select size="small" label="Loại" value={targetType} sx={{ minWidth: 160 }}
                   onChange={(e) => { setTargetType(e.target.value); setPage(0); }}>
          <MenuItem value="">Tất cả</MenuItem>
          {['POST', 'COMMENT', 'GROUP', 'USER', 'MESSAGE'].map((t) => (
            <MenuItem key={t} value={t}>{TARGET_LABEL[t]}</MenuItem>
          ))}
        </TextField>
      </Stack>

      {!isLoading && items.length === 0 && (
        <Paper><EmptyState icon={ShieldCheck} title="Không có báo cáo nào" description="Không có báo cáo nào khớp với bộ lọc này." /></Paper>
      )}

      <Stack spacing={1.5}>
        {items.map((r) => (
          <Paper key={r.id} sx={{ p: 2, display: 'flex', flexWrap: 'wrap', gap: 2, alignItems: 'center' }}>
            <Box sx={{ flex: '1 1 260px', minWidth: 0 }}>
              <Stack direction="row" spacing={1} useFlexGap sx={{ alignItems: 'center', flexWrap: 'wrap', mb: 0.75 }}>
                <Chip size="small" label={TARGET_LABEL[r.targetType]} />
                <Chip size="small" variant="outlined" label={REASON_LABEL[r.reason]} />
                {r.pendingOnTarget > 1 && (
                  <Chip size="small" color="error" label={`${r.pendingOnTarget} báo cáo`} />
                )}
              </Stack>
              <Typography noWrap sx={{ color: 'secondary.main', fontWeight: 500 }}>{stripMarkup(r.preview)}</Typography>
              <Typography variant="body2" color="text.secondary">
                {r.reporter?.fullName ?? 'Không rõ'} báo cáo {r.accused?.fullName ?? 'không rõ'} ·{' '}
                {new Date(r.createdAt).toLocaleString('vi-VN')}
              </Typography>
            </Box>
            <Button variant={r.status === 'PENDING' ? 'contained' : 'outlined'} onClick={() => setSelected(r)}
                    sx={{ ml: 'auto' }}>
              {r.status === 'PENDING' ? 'Xem xét' : 'Chi tiết'}
            </Button>
          </Paper>
        ))}
      </Stack>

      {data && data.totalElements > data.size && (
        <Box display="flex" justifyContent="center" mt={2}>
          <Pagination page={page + 1} count={Math.ceil(data.totalElements / data.size)}
                      onChange={(_, value) => setPage(value - 1)} />
        </Box>
      )}

      <HandleReportDialog key={selected?.id} report={selected} onClose={() => setSelected(null)} />
    </>
  );
}
