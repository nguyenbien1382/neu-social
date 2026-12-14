import { useEffect, useId, useMemo, useRef, useState } from 'react';
import {
  Box, Button, ButtonBase, Divider, IconButton, InputAdornment, Popover, Stack, TextField, Typography,
} from '@mui/material';
import { Calendar, ChevronLeft, ChevronRight, Clock } from 'lucide-react';

const WEEKDAYS = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'];
const HOURS = Array.from({ length: 24 }, (_, i) => i);
const MINUTES = Array.from({ length: 60 }, (_, i) => i);

const pad2 = (n) => String(n).padStart(2, '0');

/** Parses "YYYY-MM-DDTHH:mm" into local wall-clock parts (month is 0-indexed). */
function parseLocalValue(value) {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(value || '');
  if (!m) return null;
  const year = Number(m[1]);
  const month = Number(m[2]) - 1;
  const day = Number(m[3]);
  const hour = Number(m[4]);
  const minute = Number(m[5]);
  const check = new Date(year, month, day, hour, minute);
  if (Number.isNaN(check.getTime()) || check.getMonth() !== month || check.getDate() !== day) return null;
  return { year, month, day, hour, minute };
}

function serializeLocalValue({ year, month, day, hour, minute }) {
  return `${year}-${pad2(month + 1)}-${pad2(day)}T${pad2(hour)}:${pad2(minute)}`;
}

/** Formats wall-clock parts as Vietnamese "dd/mm/yy HH:mm". */
function formatDisplay(parts) {
  if (!parts) return '';
  const yy = String(parts.year).slice(-2);
  return `${pad2(parts.day)}/${pad2(parts.month + 1)}/${yy} ${pad2(parts.hour)}:${pad2(parts.minute)}`;
}

function defaultParts(defaultTime) {
  const now = new Date();
  let hour = (now.getHours() + 1) % 24;
  let minute = 0;
  let base = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  if (defaultTime) {
    const m = /^(\d{1,2}):(\d{2})$/.exec(defaultTime);
    if (m) {
      hour = Math.min(23, Math.max(0, Number(m[1])));
      minute = Math.min(59, Math.max(0, Number(m[2])));
      const candidate = new Date(base.getFullYear(), base.getMonth(), base.getDate(), hour, minute);
      if (candidate.getTime() <= now.getTime()) {
        base = new Date(base.getFullYear(), base.getMonth(), base.getDate() + 1);
      }
    }
  } else if (now.getHours() === 23) {
    base = new Date(base.getFullYear(), base.getMonth(), base.getDate() + 1);
  }
  return { year: base.getFullYear(), month: base.getMonth(), day: base.getDate(), hour, minute };
}

function buildCalendarCells(year, month) {
  const firstDow = (new Date(year, month, 1).getDay() + 6) % 7; // Monday = 0
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const prevMonthDays = new Date(year, month, 0).getDate();
  const cells = [];

  for (let i = firstDow - 1; i >= 0; i -= 1) {
    const d = new Date(year, month - 1, prevMonthDays - i);
    cells.push({ year: d.getFullYear(), month: d.getMonth(), day: d.getDate(), outside: true });
  }
  for (let day = 1; day <= daysInMonth; day += 1) {
    cells.push({ year, month, day, outside: false });
  }
  let nextDay = 1;
  while (cells.length < 42) {
    const d = new Date(year, month + 1, nextDay);
    cells.push({ year: d.getFullYear(), month: d.getMonth(), day: d.getDate(), outside: true });
    nextDay += 1;
  }
  return cells;
}

const sameDay = (a, b) => a && b && a.year === b.year && a.month === b.month && a.day === b.day;
const dayKey = ({ year, month, day }) => year * 10000 + month * 100 + day;

/**
 * Accessible Vietnamese date-time picker with dd/mm/yy HH:mm display and an explicit "Xác nhận" button.
 * Value & onChange use local ISO format "YYYY-MM-DDTHH:mm" (drop-in replacement for datetime-local).
 */
export default function DateTimePickerField({
  label,
  value,
  onChange,
  required = false,
  disabled = false,
  disablePast = false,
  defaultTime,
  margin = 'normal',
  fullWidth = true,
  size = 'medium',
  helperText,
  error = false,
  name,
  inputLabelSx,
  inputTextSx,
  sx,
}) {
  const popoverId = useId();
  const anchorRef = useRef(null);
  const hourListRef = useRef(null);
  const minuteListRef = useRef(null);

  const [anchorEl, setAnchorEl] = useState(null);
  const open = Boolean(anchorEl);
  const [draft, setDraft] = useState(() => parseLocalValue(value) ?? defaultParts(defaultTime));
  const [view, setView] = useState(() => ({ year: draft.year, month: draft.month }));

  const committed = useMemo(() => parseLocalValue(value), [value]);
  const displayValue = useMemo(() => formatDisplay(open ? draft : committed), [open, draft, committed]);

  const today = useMemo(() => {
    const n = new Date();
    return { year: n.getFullYear(), month: n.getMonth(), day: n.getDate() };
  }, []);
  const todayKey = dayKey(today);

  const cells = useMemo(() => buildCalendarCells(view.year, view.month), [view.year, view.month]);

  // Center the selected hour & minute items when opening the picker
  useEffect(() => {
    if (!open) return undefined;
    const frame = requestAnimationFrame(() => {
      hourListRef.current?.querySelector('[data-selected="true"]')?.scrollIntoView({ block: 'center' });
      minuteListRef.current?.querySelector('[data-selected="true"]')?.scrollIntoView({ block: 'center' });
    });
    return () => cancelAnimationFrame(frame);
  }, [open]);

  const openPicker = () => {
    if (disabled) return;
    const initial = parseLocalValue(value) ?? defaultParts(defaultTime);
    setDraft(initial);
    setView({ year: initial.year, month: initial.month });
    setAnchorEl(anchorRef.current);
  };

  const closePicker = () => setAnchorEl(null);

  const confirm = () => {
    onChange(serializeLocalValue(draft));
    setAnchorEl(null);
  };

  const shiftMonth = (delta) => {
    setView(({ year, month }) => {
      const next = new Date(year, month + delta, 1);
      return { year: next.getFullYear(), month: next.getMonth() };
    });
  };

  const selectToday = () => {
    const n = new Date();
    const next = { year: n.getFullYear(), month: n.getMonth(), day: n.getDate(), hour: draft.hour, minute: draft.minute };
    setDraft(next);
    setView({ year: next.year, month: next.month });
  };

  const prevMonthDisabled = disablePast
    && (view.year < today.year || (view.year === today.year && view.month <= today.month));

  const handleFieldKeyDown = (e) => {
    if (e.key === 'Enter' || e.key === ' ' || e.key === 'ArrowDown') {
      e.preventDefault();
      openPicker();
    }
  };

  return (
    <>
      <Box ref={anchorRef} sx={sx}>
        <TextField
          fullWidth={fullWidth}
          margin={margin}
          size={size}
          name={name}
          label={label}
          required={required}
          disabled={disabled}
          error={error}
          helperText={helperText}
          value={displayValue}
          placeholder="dd/mm/yy HH:mm"
          onClick={openPicker}
          onKeyDown={handleFieldKeyDown}
          slotProps={{
            inputLabel: { shrink: true, sx: inputLabelSx },
            htmlInput: {
              readOnly: true,
              'aria-haspopup': 'dialog',
              'aria-expanded': open,
              'aria-controls': open ? popoverId : undefined,
              style: { cursor: disabled ? 'default' : 'pointer' },
            },
            input: {
              sx: inputTextSx,
              endAdornment: (
                <InputAdornment position="end">
                  <IconButton
                    type="button"
                    size="small"
                    edge="end"
                    disabled={disabled}
                    aria-label="Mở lịch chọn ngày giờ"
                    onClick={(e) => {
                      e.stopPropagation();
                      openPicker();
                    }}
                  >
                    <Calendar size={18} />
                  </IconButton>
                </InputAdornment>
              ),
            },
          }}
        />
      </Box>

      <Popover
        id={popoverId}
        open={open}
        anchorEl={anchorEl}
        onClose={closePicker}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
        transformOrigin={{ vertical: 'top', horizontal: 'left' }}
        slotProps={{
          paper: {
            role: 'dialog',
            'aria-label': 'Chọn ngày và giờ',
            sx: { mt: 0.75, width: { xs: 'min(312px, calc(100vw - 24px))', sm: 420 }, overflow: 'hidden' },
          },
        }}
      >
        <Stack direction={{ xs: 'column', sm: 'row' }}>
          {/* Calendar pane */}
          <Box sx={{ p: 1.5, flex: 1 }}>
            <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 1 }}>
              <IconButton type="button" size="small" aria-label="Tháng trước" disabled={prevMonthDisabled}
                          onClick={() => shiftMonth(-1)}>
                <ChevronLeft size={18} />
              </IconButton>
              <Typography variant="subtitle2" component="div" sx={{ fontWeight: 700 }}>
                Tháng {view.month + 1}, {view.year}
              </Typography>
              <IconButton type="button" size="small" aria-label="Tháng sau" onClick={() => shiftMonth(1)}>
                <ChevronRight size={18} />
              </IconButton>
            </Stack>

            <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 0.25, mb: 0.5 }}>
              {WEEKDAYS.map((w) => (
                <Typography key={w} variant="caption" align="center" color="text.secondary"
                            sx={{ fontWeight: 700, py: 0.25, fontSize: '0.75rem' }}>
                  {w}
                </Typography>
              ))}
            </Box>

            <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 0.25 }}>
              {cells.map((cell) => {
                const key = dayKey(cell);
                const isPast = disablePast && key < todayKey;
                const isSelected = sameDay(cell, draft);
                const isToday = sameDay(cell, today);
                return (
                  <ButtonBase
                    key={`${cell.year}-${cell.month}-${cell.day}`}
                    type="button"
                    disabled={isPast}
                    aria-pressed={isSelected}
                    aria-current={isToday ? 'date' : undefined}
                    aria-label={`${pad2(cell.day)}/${pad2(cell.month + 1)}/${String(cell.year).slice(-2)}`}
                    onClick={() => {
                      setDraft((d) => ({ ...d, year: cell.year, month: cell.month, day: cell.day }));
                      if (cell.outside) setView({ year: cell.year, month: cell.month });
                    }}
                    sx={{
                      minWidth: 32,
                      minHeight: 30,
                      borderRadius: 2,
                      fontSize: '0.8125rem',
                      fontWeight: isSelected || isToday ? 700 : 500,
                      fontVariantNumeric: 'tabular-nums',
                      color: isSelected
                        ? 'primary.contrastText'
                        : isPast || cell.outside
                          ? 'text.disabled'
                          : 'text.primary',
                      bgcolor: isSelected ? 'primary.dark' : 'transparent',
                      border: isToday && !isSelected ? 1.5 : 0,
                      borderColor: 'primary.main',
                      '&:hover': !isPast
                        ? { bgcolor: isSelected ? 'brand.tealDeep' : 'action.hover' }
                        : undefined,
                    }}
                  >
                    {cell.day}
                  </ButtonBase>
                );
              })}
            </Box>
          </Box>

          <Divider orientation="vertical" flexItem sx={{ display: { xs: 'none', sm: 'block' } }} />
          <Divider sx={{ display: { xs: 'block', sm: 'none' } }} />

          {/* Time pane (24h) */}
          <Box sx={{ p: 1.5, width: { xs: '100%', sm: 144 }, display: 'flex', flexDirection: 'column' }}>
            <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center', justifyContent: 'center', mb: 1, color: 'text.secondary' }}>
              <Clock size={14} aria-hidden="true" />
              <Typography variant="caption" sx={{ fontWeight: 700 }}>Giờ : Phút</Typography>
            </Stack>
            <Stack direction="row" spacing={0.75} sx={{ flex: 1 }}>
              <Box
                ref={hourListRef}
                role="listbox"
                aria-label="Chọn giờ"
                sx={{
                  flex: 1, maxHeight: { xs: 128, sm: 208 }, overflowY: 'auto', scrollbarWidth: 'thin',
                  display: 'flex', flexDirection: 'column', gap: 0.25, pr: 0.25,
                }}
              >
                {HOURS.map((h) => {
                  const selected = draft.hour === h;
                  return (
                    <ButtonBase
                      key={h}
                      type="button"
                      role="option"
                      aria-selected={selected}
                      data-selected={selected ? 'true' : undefined}
                      onClick={() => setDraft((d) => ({ ...d, hour: h }))}
                      sx={{
                        minHeight: 32,
                        borderRadius: 1.5,
                        fontSize: '0.8125rem',
                        fontWeight: selected ? 700 : 500,
                        fontVariantNumeric: 'tabular-nums',
                        color: selected ? 'primary.contrastText' : 'text.primary',
                        bgcolor: selected ? 'primary.dark' : 'transparent',
                        '&:hover': { bgcolor: selected ? 'brand.tealDeep' : 'action.hover' },
                      }}
                    >
                      {pad2(h)}
                    </ButtonBase>
                  );
                })}
              </Box>

              <Box
                ref={minuteListRef}
                role="listbox"
                aria-label="Chọn phút"
                sx={{
                  flex: 1, maxHeight: { xs: 128, sm: 208 }, overflowY: 'auto', scrollbarWidth: 'thin',
                  display: 'flex', flexDirection: 'column', gap: 0.25, pr: 0.25,
                }}
              >
                {MINUTES.map((m) => {
                  const selected = draft.minute === m;
                  return (
                    <ButtonBase
                      key={m}
                      type="button"
                      role="option"
                      aria-selected={selected}
                      data-selected={selected ? 'true' : undefined}
                      onClick={() => setDraft((d) => ({ ...d, minute: m }))}
                      sx={{
                        minHeight: 32,
                        borderRadius: 1.5,
                        fontSize: '0.8125rem',
                        fontWeight: selected ? 700 : 500,
                        fontVariantNumeric: 'tabular-nums',
                        color: selected ? 'primary.contrastText' : 'text.primary',
                        bgcolor: selected ? 'primary.dark' : 'transparent',
                        '&:hover': { bgcolor: selected ? 'brand.tealDeep' : 'action.hover' },
                      }}
                    >
                      {pad2(m)}
                    </ButtonBase>
                  );
                })}
              </Box>
            </Stack>
          </Box>
        </Stack>

        <Divider />

        {/* Footer actions with explicit Confirm button */}
        <Stack direction="row" spacing={1} sx={{ px: 1.5, py: 1, alignItems: 'center', justifyContent: 'space-between' }}>
          <Button type="button" size="small" onClick={selectToday}>Hôm nay</Button>
          <Stack direction="row" spacing={1}>
            <Button type="button" size="small" color="inherit" onClick={closePicker}>Hủy</Button>
            <Button type="button" size="small" variant="contained" onClick={confirm}>Xác nhận</Button>
          </Stack>
        </Stack>
      </Popover>
    </>
  );
}
