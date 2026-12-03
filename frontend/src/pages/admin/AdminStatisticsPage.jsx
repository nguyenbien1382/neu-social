import { useId, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Alert, Box, Button, CircularProgress, MenuItem, Paper, Tab, Table, TableBody, TableCell, TableFooter, TableHead,
  TableRow, Tabs, TextField,
} from '@mui/material';
import { FileDown } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { useAdminStats } from '../../hooks/useAdmin';
import { useMajors } from '../../hooks/useProfile';
import { REASON_LABEL } from '../../utils/adminLabels';
import { getErrorMessage } from '../../utils/errors';
import PageHeader from '../../components/ui/PageHeader';
import { ErrorState, LoadingState } from '../../components/ui/States';
import { BarList, MonthlyBars, PeriodFilter, StatTiles } from '../../components/admin/StatsParts';
import { countRows, findField, monthLabel, num, periodInvalid, periodParams, presetPeriod } from '../../utils/stats';

const TABS = [
  ['users', 'Người dùng'],
  ['courses', 'Bài viết & tài liệu theo học phần'],
  ['violations', 'Xử lý vi phạm'],
];

// The measures an admin can take when handling a report (see HandleReportDialog)
const MEASURE_LABEL = {
  HIDE_CONTENT: 'Gỡ nội dung',
  WARN_USER: 'Cảnh cáo',
  SUSPEND_ACCOUNT: 'Tạm khóa tài khoản',
  LOCK_ACCOUNT: 'Khóa tài khoản',
  LOCK_GROUP: 'Khóa nhóm',
};

// Other names the server may use for the same measures (e.g. the admin-log action names)
const MEASURE_ALIASES = {
  HIDE_POST: 'HIDE_CONTENT', HIDE_COMMENT: 'HIDE_CONTENT', REMOVE_CONTENT: 'HIDE_CONTENT',
  DELETE_CONTENT: 'HIDE_CONTENT', HIDE: 'HIDE_CONTENT',
  WARN: 'WARN_USER', WARNING: 'WARN_USER',
  LOCK_USER: 'LOCK_ACCOUNT', LOCK: 'LOCK_ACCOUNT', BAN: 'LOCK_ACCOUNT', BAN_USER: 'LOCK_ACCOUNT',
};

/** Loading, error, or the content once the data is there */
function Loaded({ query, children }) {
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={query.refetch} /></Paper>;
  if (!query.data) return <LoadingState />;
  return children(query.data);
}

async function exportErrorMessage(err) {
  const data = err?.response?.data;
  if (data instanceof Blob && data.type?.includes('json')) {
    try {
      const parsed = JSON.parse(await data.text());
      if (parsed?.message) return parsed.message;
    } catch { /* fallback below */ }
  }
  return getErrorMessage(err);
}

function ExportPdfButton({ type, params = {}, disabled = false, label = 'Xuất PDF', variant = 'outlined', sx, onError }) {
  const [busy, setBusy] = useState(false);

  const handleClick = async () => {
    setBusy(true);
    onError?.('');
    try {
      await adminApi.exportStats(type, params);
    } catch (err) {
      onError?.(await exportErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Button variant={variant} size="medium" disabled={disabled || busy} onClick={handleClick}
            startIcon={busy ? <CircularProgress size={16} color="inherit" /> : <FileDown size={18} />}
            sx={{ whiteSpace: 'nowrap', height: 40, ...sx }}>
      {busy ? 'Đang xuất...' : label}
    </Button>
  );
}

// 3.5.1 - new, active and locked accounts in a period, optionally for one major
function UserStats({ onExportError }) {
  const [period, setPeriod] = useState(() => presetPeriod('year'));
  const [majorId, setMajorId] = useState('');
  const { data: majors = [] } = useMajors();
  const invalid = periodInvalid(period);
  const params = { ...periodParams(period), ...(majorId !== '' && { majorId }) };
  const query = useAdminStats('users', params, !invalid);

  return (
    <>
      <PeriodFilter value={period} onChange={setPeriod}>
        <TextField select size="small" label="Chuyên ngành" value={majorId} sx={{ minWidth: 240 }}
                   onChange={(e) => setMajorId(e.target.value)}>
          <MenuItem value="">Tất cả chuyên ngành</MenuItem>
          {majors.map((m) => <MenuItem key={m.id} value={m.id}>{m.name}</MenuItem>)}
        </TextField>
        <ExportPdfButton type="users" params={params} disabled={invalid} onError={onExportError}
                         sx={{ ml: { sm: 'auto' } }} />
      </PeriodFilter>

      {!invalid && (
        <Loaded query={query}>
          {(d) => (
            <>
              <StatTiles items={[
                { label: 'Tài khoản mới', value: d.newUsers, hint: 'Đăng ký trong kỳ' },
                { label: 'Đang hoạt động', value: d.activeUsers },
                { label: 'Bị khóa', value: d.lockedUsers },
                { label: 'Chưa kích hoạt', value: d.inactiveUsers, hint: 'Chưa xác thực email' },
              ]} />
              <MonthlyBars title="Người dùng mới theo tháng" unit="tài khoản"
                           rows={(d.monthly ?? []).map((r) => ({
                             key: r.month, label: monthLabel(r.month), value: r.count ?? r.newUsers ?? 0,
                           }))} />
            </>
          )}
        </Loaded>
      )}
    </>
  );
}

// 3.5.2 - posts, attachments, groups and interactions per course, most posts first, with a total row
// [column, label, names the server may use for it]
const COURSE_COLUMNS = [
  ['postCount', 'Số bài viết', ['postCount', 'posts', 'postsCount', 'totalPosts']],
  ['documentCount', 'Số tài liệu đính kèm',
    ['documentCount', 'documents', 'documentsCount', 'attachmentCount', 'attachments', 'fileCount', 'totalDocuments']],
  ['groupCount', 'Số nhóm', ['groupCount', 'groups', 'groupsCount', 'totalGroups']],
  ['interactionCount', 'Tổng lượt tương tác',
    ['interactionCount', 'interactions', 'interactionsCount', 'totalInteractions', 'engagementCount']],
];

/** The row's value for a column, or null when the server did not send that field at all */
const cell = (row, names) => {
  const name = names.find((n) => typeof row[n] === 'number');
  return name ? row[name] : null;
};

function CourseStats({ onExportError }) {
  const captionId = useId();
  const query = useAdminStats('courses', {});

  return (
    <>
      <Box sx={{ display: 'flex', justifyContent: 'flex-end', mb: 2 }}>
        <ExportPdfButton type="courses" onError={onExportError} />
      </Box>
      <Loaded query={query}>
      {(d) => {
        // The list itself, or the first list inside the response ({ items }, { rows }, { courses }, ...)
        const list = Array.isArray(d) ? d : Object.values(d ?? {}).find(Array.isArray) ?? [];
        const rows = list
          .map((r) => ({ ...r, ...Object.fromEntries(COURSE_COLUMNS.map(([key, , names]) => [key, cell(r, names)])) }))
          .sort((a, b) => (b.postCount ?? 0) - (a.postCount ?? 0));
        // A column the server never sends shows a dash, so a missing field is not mistaken for zero
        const total = Object.fromEntries(COURSE_COLUMNS.map(([key]) => [
          key, rows.some((r) => r[key] != null) ? rows.reduce((s, r) => s + (r[key] ?? 0), 0) : null,
        ]));
        const show = (v) => (v == null ? '—' : num(v));
        const numCell = { fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap' };

        return (
          <Paper tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto' }}>
            <Table sx={{ minWidth: 860 }}>
              <caption id={captionId} className="visually-hidden">Thống kê bài viết và tài liệu theo học phần</caption>
              <TableHead>
                <TableRow>
                  <TableCell>Mã học phần</TableCell><TableCell>Tên học phần</TableCell>
                  {COURSE_COLUMNS.map(([key, label]) => <TableCell key={key} align="right">{label}</TableCell>)}
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((r) => (
                  <TableRow key={r.id ?? r.courseId ?? r.code} hover>
                    <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{r.code}</TableCell>
                    <TableCell>{r.name}</TableCell>
                    {COURSE_COLUMNS.map(([key]) => <TableCell key={key} align="right" sx={numCell}>{show(r[key])}</TableCell>)}
                  </TableRow>
                ))}
                {rows.length === 0 && (
                  <TableRow>
                    <TableCell colSpan={6} align="center" sx={{ py: 4, color: 'text.secondary' }}>Chưa có học phần nào.</TableCell>
                  </TableRow>
                )}
              </TableBody>
              {rows.length > 0 && (
                <TableFooter>
                  <TableRow sx={{ bgcolor: 'surface.muted', '& td': { fontWeight: 700, color: 'text.primary', fontSize: '0.875rem' } }}>
                    <TableCell colSpan={2}>Tổng cộng ({num(rows.length)} học phần)</TableCell>
                    {COURSE_COLUMNS.map(([key]) => <TableCell key={key} align="right" sx={numCell}>{show(total[key])}</TableCell>)}
                  </TableRow>
                </TableFooter>
              )}
            </Table>
          </Paper>
        );
      }}
      </Loaded>
    </>
  );
}

// 3.5.3 - reports received in a period, how they ended, and counts per reason and per measure
function ViolationStats({ onExportError }) {
  const [period, setPeriod] = useState(() => presetPeriod('month'));
  const invalid = periodInvalid(period);
  const params = periodParams(period);
  const query = useAdminStats('violations', params, !invalid);

  return (
    <>
      <PeriodFilter value={period} onChange={setPeriod}>
        <ExportPdfButton type="violations" params={params} disabled={invalid} onError={onExportError}
                         sx={{ ml: { sm: 'auto' } }} />
      </PeriodFilter>
      {!invalid && (
        <Loaded query={query}>
          {(d) => {
            const total = d.total ?? d.totalReports ?? 0;
            const reasons = findField(d, /reason/i);
            const measures = findField(d, /measure|action|sanction|penalt|punish/i);
            return (
              <>
                <StatTiles items={[
                  { label: 'Báo cáo nhận được', value: total },
                  { label: 'Đã xử lý', value: d.resolved },
                  { label: 'Đã bác bỏ', value: d.rejected },
                  { label: 'Còn chờ xử lý', value: d.pending },
                ]} />
                <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: 'repeat(auto-fit, minmax(min(300px, 100%), 1fr))' }}>
                  <BarList title="Theo lý do báo cáo" total={total} missing={!reasons}
                           rows={countRows(reasons, REASON_LABEL)} />
                  <BarList title="Theo biện pháp xử lý"
                           hint="Số lượt áp dụng; một báo cáo có thể kèm nhiều biện pháp cùng lúc."
                           missing={!measures}
                           rows={countRows(measures, MEASURE_LABEL, MEASURE_ALIASES)
                             .filter((r) => r.key !== 'LOCK_GROUP' || r.value > 0)} />
                </Box>
              </>
            );
          }}
        </Loaded>
      )}
    </>
  );
}

export default function AdminStatisticsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [exportError, setExportError] = useState('');
  const tab = TABS.some(([k]) => k === searchParams.get('tab')) ? searchParams.get('tab') : 'users';

  return (
    <>
      <PageHeader title="Thống kê"
                  subtitle="Báo cáo người dùng, nội dung theo học phần và tình hình xử lý vi phạm."
                  action={(
                    <ExportPdfButton type="all" label="Xuất báo cáo tổng hợp (.pdf)" variant="contained"
                                     onError={setExportError} />
                  )}
                  sx={{ mb: 1.5 }} />
      {exportError && (
        <Alert severity="error" onClose={() => setExportError('')} sx={{ mb: 2 }}>{exportError}</Alert>
      )}
      <Tabs value={tab} onChange={(_, v) => { setExportError(''); setSearchParams({ tab: v }, { replace: true }); }}
            variant="scrollable" allowScrollButtonsMobile aria-label="Loại thống kê"
            sx={{ mb: 2.5, borderBottom: 1, borderColor: 'divider' }}>
        {TABS.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
      </Tabs>

      {tab === 'users' && <UserStats onExportError={setExportError} />}
      {tab === 'courses' && <CourseStats onExportError={setExportError} />}
      {tab === 'violations' && <ViolationStats onExportError={setExportError} />}
    </>
  );
}
