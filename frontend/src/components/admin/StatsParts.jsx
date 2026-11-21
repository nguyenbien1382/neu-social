import { useId, useState } from 'react';
import {
  Box, Button, Chip, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Tooltip,
  Typography,
} from '@mui/material';
import { PRESETS, num, periodInvalid, presetPeriod } from '../../utils/stats';

/** From/to dates with quick presets. `children` are extra filters on the same row. */
export function PeriodFilter({ value, onChange, children }) {
  const active = PRESETS.find(([, , make]) => {
    const p = make();
    return p.from === value.from && p.to === value.to;
  })?.[0];
  const invalid = periodInvalid(value);

  return (
    <Stack spacing={1.25} sx={{ mb: 2.5 }}>
      <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
        {PRESETS.map(([key, label]) => (
          <Chip key={key} label={label} clickable color={active === key ? 'primary' : 'default'}
                variant={active === key ? 'filled' : 'outlined'} onClick={() => onChange(presetPeriod(key))} />
        ))}
      </Stack>
      <Stack direction="row" spacing={1.5} useFlexGap sx={{ flexWrap: 'wrap', alignItems: 'flex-start' }}>
        <TextField type="date" size="small" label="Từ ngày" value={value.from} sx={{ width: 170 }}
                   slotProps={{ inputLabel: { shrink: true } }} error={invalid}
                   onChange={(e) => onChange({ ...value, from: e.target.value })} />
        <TextField type="date" size="small" label="Đến ngày" value={value.to} sx={{ width: 170 }}
                   slotProps={{ inputLabel: { shrink: true } }} error={invalid}
                   helperText={invalid ? 'Phải sau ngày bắt đầu' : undefined}
                   onChange={(e) => onChange({ ...value, to: e.target.value })} />
        {children}
      </Stack>
    </Stack>
  );
}

export function StatTiles({ items }) {
  return (
    <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: 'repeat(auto-fill, minmax(190px, 1fr))', mb: 3 }}>
      {items.map(({ label, value, hint }) => (
        <Paper key={label} sx={{ p: 2 }}>
          <Typography variant="body2" color="text.secondary">{label}</Typography>
          <Typography variant="h4" component="p" sx={{ mt: 0.5, fontVariantNumeric: 'tabular-nums' }}>
            {num(value)}
          </Typography>
          {hint && <Typography variant="caption" color="text.secondary">{hint}</Typography>}
        </Paper>
      ))}
    </Box>
  );
}

/**
 * One series of monthly counts as vertical bars: one hue, rounded tops on a shared baseline, a hover
 * tooltip per month (the whole column is the hover target), and a table view of the same numbers.
 */
export function MonthlyBars({ title, rows, unit }) {
  const captionId = useId();
  const [asTable, setAsTable] = useState(false);
  const max = Math.max(1, ...rows.map((r) => r.value));
  const total = rows.reduce((s, r) => s + r.value, 0);
  // With many months, label every other one so the labels never collide
  const every = rows.length > 12 ? Math.ceil(rows.length / 12) : 1;

  return (
    <Paper sx={{ p: 2 }}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'flex-start', gap: 1 }}>
        <Box>
          <Typography variant="subtitle2" component="h3">{title}</Typography>
          <Typography variant="caption" color="text.secondary">Tổng trong kỳ: {num(total)} {unit}</Typography>
        </Box>
        {rows.length > 0 && (
          <Button size="small" onClick={() => setAsTable((v) => !v)}>{asTable ? 'Xem biểu đồ' : 'Xem dạng bảng'}</Button>
        )}
      </Stack>

      {rows.length === 0 ? (
        <Typography variant="body2" color="text.secondary" sx={{ py: 4, textAlign: 'center' }}>
          Không có dữ liệu trong kỳ này.
        </Typography>
      ) : asTable ? (
        <Box tabIndex={0} role="region" aria-labelledby={captionId} sx={{ overflowX: 'auto', mt: 1 }}>
          <Table size="small">
            <caption id={captionId} className="visually-hidden">{title}</caption>
            <TableHead><TableRow><TableCell>Tháng</TableCell><TableCell align="right">Số {unit}</TableCell></TableRow></TableHead>
            <TableBody>
              {rows.map((r) => (
                <TableRow key={r.key}>
                  <TableCell>{r.label}</TableCell>
                  <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>{num(r.value)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Box>
      ) : (
        <Box sx={{ display: 'flex', mt: 2 }}>
          {/* Recessive y-axis: just the top value and zero */}
          <Box sx={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between', height: 180,
                     pr: 1, color: 'text.secondary', fontSize: '0.75rem', fontVariantNumeric: 'tabular-nums',
                     textAlign: 'right' }}>
            <span>{num(max)}</span><span>0</span>
          </Box>
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Box role="img" aria-label={`${title}: ${rows.map((r) => `${r.label} ${r.value}`).join(', ')}`}
                 sx={{ display: 'flex', alignItems: 'flex-end', height: 180, gap: '2px',
                       borderBottom: 1, borderColor: 'divider',
                       backgroundImage: (t) => `linear-gradient(${t.palette.divider} 1px, transparent 1px)`,
                       backgroundSize: '100% 50%' }}>
              {rows.map((r) => (
                <Tooltip key={r.key} title={`${r.label}: ${num(r.value)} ${unit}`} placement="top" arrow>
                  <Box sx={{ flex: 1, height: '100%', display: 'flex', alignItems: 'flex-end', justifyContent: 'center',
                             cursor: 'default', '&:hover > div': { opacity: 1 } }}>
                    <Box sx={{ width: '100%', maxWidth: 40, bgcolor: 'primary.main', borderRadius: '4px 4px 0 0',
                               opacity: 0.85, transition: 'opacity 160ms',
                               height: r.value === 0 ? 0 : `${Math.max(2, (r.value / max) * 100)}%` }} />
                  </Box>
                </Tooltip>
              ))}
            </Box>
            <Box sx={{ display: 'flex', gap: '2px', mt: 0.5 }}>
              {rows.map((r, i) => (
                <Typography key={r.key} variant="caption" color="text.secondary" noWrap
                            sx={{ flex: 1, textAlign: 'center', minWidth: 0 }}>
                  {i % every === 0 ? r.label : ''}
                </Typography>
              ))}
            </Box>
          </Box>
        </Box>
      )}
    </Paper>
  );
}

/** Counts per category as horizontal bars, scaled to the largest, with the count and share beside each. */
export function BarList({ title, hint, rows, total, missing }) {
  const max = Math.max(1, ...rows.map((r) => r.value));
  return (
    <Paper sx={{ p: 2 }}>
      <Typography variant="subtitle2" component="h3" sx={{ mb: missing || hint ? 0.25 : 1.5 }}>{title}</Typography>
      {missing ? (
        <Typography variant="caption" color="warning.main" component="p" sx={{ mb: 1.5 }}>
          Máy chủ không gửi số liệu này, các số bên dưới chưa phải số thật.
        </Typography>
      ) : hint && (
        <Typography variant="caption" color="text.secondary" component="p" sx={{ mb: 1.5 }}>
          {hint}
        </Typography>
      )}
      <Stack spacing={1.25} component="ul" role="list" sx={{ listStyle: 'none', m: 0, p: 0 }}>
        {rows.map((r) => (
          <Box component="li" key={r.key}>
            <Stack direction="row" sx={{ justifyContent: 'space-between', gap: 1, mb: 0.5 }}>
              <Typography variant="body2">{r.label}</Typography>
              <Typography variant="body2" sx={{ fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap' }}>
                <b>{num(r.value)}</b>
                {total > 0 && <Box component="span" sx={{ color: 'text.secondary' }}> · {Math.round((r.value / total) * 100)}%</Box>}
              </Typography>
            </Stack>
            <Box sx={{ height: 8, borderRadius: 4, bgcolor: 'surface.muted', overflow: 'hidden' }}>
              <Box sx={{ height: '100%', width: `${(r.value / max) * 100}%`, bgcolor: 'primary.main',
                         borderRadius: 4, transition: 'width 240ms' }} />
            </Box>
          </Box>
        ))}
      </Stack>
    </Paper>
  );
}
