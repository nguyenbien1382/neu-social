export const num = (n) => (n ?? 0).toLocaleString('vi-VN');

// Local yyyy-mm-dd (toISOString would shift the day for UTC+7)
const ymd = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

const today = () => new Date();

export const PRESETS = [
  ['month', 'Tháng này', () => { const t = today(); return { from: ymd(new Date(t.getFullYear(), t.getMonth(), 1)), to: ymd(t) }; }],
  ['30d', '30 ngày qua', () => { const t = today(); return { from: ymd(new Date(t.getFullYear(), t.getMonth(), t.getDate() - 29)), to: ymd(t) }; }],
  ['year', 'Năm nay', () => { const t = today(); return { from: ymd(new Date(t.getFullYear(), 0, 1)), to: ymd(t) }; }],
  ['all', 'Toàn bộ', () => ({ from: '', to: '' })],
];

export const presetPeriod = (key) => PRESETS.find(([k]) => k === key)[2]();

/** Only the dates that are set, so "Toàn bộ" sends no date at all */
export const periodParams = ({ from, to }) => ({ ...(from && { from }), ...(to && { to }) });

export const periodInvalid = ({ from, to }) => Boolean(from && to && from > to);

/** "2026-03" -> "T3/2026"; anything else is shown as is */
export const monthLabel = (m) => {
  const match = /^(\d{4})-(\d{2})/.exec(m ?? '');
  return match ? `T${Number(match[2])}/${match[1]}` : String(m ?? '');
};

/** The first field of `data` whose name matches `pattern` and holds a list or a map (not a plain number) */
export const findField = (data, pattern) =>
  Object.entries(data ?? {}).find(([k, v]) => pattern.test(k) && v && typeof v === 'object')?.[1];

const COUNT_FIELDS = ['count', 'total', 'value', 'quantity', 'amount'];

/**
 * Counts from the server in any of the usual shapes:
 *   a map               { SPAM: 3 }  or  { SPAM: { count: 3 } }
 *   a list of objects   [{ reason: 'SPAM', count: 3 }]
 *   a list of tuples    [['SPAM', 3]]   (what a JPQL GROUP BY returns)
 * Keys may be the enum name, an alias of it, or its label. Every known key gets a row (0 when
 * missing), plus a row for any key the labels do not know yet.
 */
export function countRows(source, labels, aliases = {}) {
  const byLabel = Object.fromEntries(Object.entries(labels).map(([k, l]) => [l.toLowerCase(), k]));
  const normalize = (k) => {
    const s = String(k);
    const upper = s.toUpperCase();
    if (upper in labels) return upper;
    if (upper in aliases) return aliases[upper];
    return byLabel[s.toLowerCase()] ?? s;
  };
  const counts = {};
  const add = (k, v) => {
    if (k == null) return;
    const key = normalize(k);
    counts[key] = (counts[key] ?? 0) + (Number(v) || 0);
  };
  const countOf = (o) => {
    const named = COUNT_FIELDS.find((f) => typeof o[f] === 'number');
    return named ? o[named] : Object.values(o).filter((v) => typeof v === 'number').pop();
  };

  if (Array.isArray(source)) {
    source.forEach((item) => {
      if (Array.isArray(item)) add(item[0], item[1]);
      else if (item && typeof item === 'object') {
        const strings = Object.values(item).filter((v) => typeof v === 'string');
        const known = strings.find((v) => normalize(v) in labels);
        add(known ?? strings[0], countOf(item));
      }
    });
  } else if (source && typeof source === 'object') {
    Object.entries(source).forEach(([k, v]) => add(k, v && typeof v === 'object' ? countOf(v) : v));
  }

  const keys = [...Object.keys(labels), ...Object.keys(counts).filter((k) => !(k in labels))];
  return keys.map((k) => ({ key: k, label: labels[k] ?? k, value: counts[k] ?? 0 }));
}
