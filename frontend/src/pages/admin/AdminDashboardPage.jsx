import { Box, Paper, Tooltip, Typography } from '@mui/material';
import PageHeader from '../../components/ui/PageHeader';
import PageTitle from '../../components/ui/PageTitle';
import { ErrorState, LoadingState } from '../../components/ui/States';
import { useDashboard } from '../../hooks/useAdmin';

const CARDS = [
  ['activeUsers', 'Tài khoản hoạt động'], ['lockedUsers', 'Tài khoản bị khóa'],
  ['visiblePosts', 'Bài viết'], ['hiddenPosts', 'Bài viết bị ẩn'],
  ['comments', 'Bình luận'], ['activeGroups', 'Nhóm hoạt động'], ['lockedGroups', 'Nhóm bị khóa'],
  ['pendingReports', 'Báo cáo chờ xử lý'], ['handledReports', 'Báo cáo đã xử lý'],
];

function DailyBars({ title, rows, field }) {
  const max = Math.max(1, ...rows.map((r) => r[field]));
  const total = rows.reduce((sum, r) => sum + r[field], 0);
  return (
    <Paper sx={{ p: 2 }}>
      <Typography variant="subtitle2" component="h3">{title}</Typography>
      <Typography variant="caption" color="text.secondary">Tổng 14 ngày: {total}</Typography>
      <Box role="img" aria-label={`${title}: tổng ${total} trong 14 ngày gần đây`}
           sx={{ display: 'flex', alignItems: 'flex-end', gap: 0.5, height: 120, mt: 1 }}>
        {rows.map((r) => (
          <Tooltip key={r.day} title={`${r.day}: ${r[field]}`}>
            <Box tabIndex={0} aria-label={`${r.day}: ${r[field]}`} sx={{
              flex: 1, bgcolor: 'primary.main', borderRadius: '4px 4px 0 0', opacity: 0.85,
              transition: 'opacity 160ms', '&:hover, &:focus-visible': { opacity: 1 },
              height: `${Math.max(2, (r[field] / max) * 100)}%`,
            }} />
          </Tooltip>
        ))}
      </Box>
      <Box sx={{ display: 'flex', justifyContent: 'space-between' }}>
        <Typography variant="caption">{rows[0]?.day.slice(5)}</Typography>
        <Typography variant="caption">{rows[rows.length - 1]?.day.slice(5)}</Typography>
      </Box>
    </Paper>
  );
}

export default function AdminDashboardPage() {
  const { data, isLoading, isError, error, refetch } = useDashboard();

  if (isLoading) return <LoadingState />;
  if (isError) {
    return (
      <Paper>
        <PageTitle>Tổng quan</PageTitle>
        <ErrorState error={error} onRetry={refetch} />
      </Paper>
    );
  }

  return (
    <>
      <PageHeader title="Tổng quan" subtitle="Tình hình hoạt động của cộng đồng NEU Social." />
      <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: 'repeat(auto-fill, minmax(190px, 1fr))' }}>
        {CARDS.map(([field, label]) => (
          <Paper key={field} sx={{ p: 2 }}>
            <Typography variant="body2" color="text.secondary">{label}</Typography>
            <Typography variant="h4" component="p" sx={{ mt: 0.5, fontVariantNumeric: 'tabular-nums' }}>
              {data.totals[field].toLocaleString('vi-VN')}
            </Typography>
          </Paper>
        ))}
      </Box>

      <Typography variant="h6" component="h2" sx={{ mt: 4, mb: 2 }}>Hoạt động 14 ngày gần đây</Typography>
      <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: 'repeat(auto-fit, minmax(min(280px, 100%), 1fr))' }}>
        <DailyBars title="Tài khoản mới" rows={data.daily} field="newUsers" />
        <DailyBars title="Bài viết mới" rows={data.daily} field="newPosts" />
        <DailyBars title="Báo cáo vi phạm" rows={data.daily} field="newReports" />
      </Box>
    </>
  );
}
