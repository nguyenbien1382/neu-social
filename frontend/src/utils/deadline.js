/** "Còn 3 ngày", "Còn 5 giờ", "Quá hạn 2 ngày" for a deadline's dueAt */
export function dueLabel(dueAt, now = Date.now()) {
  const ms = new Date(dueAt).getTime() - now;
  const abs = Math.abs(ms);
  const hours = Math.floor(abs / 3_600_000);
  const days = Math.floor(hours / 24);
  const span = days >= 1 ? `${days} ngày` : hours >= 1 ? `${hours} giờ` : `${Math.max(1, Math.floor(abs / 60_000))} phút`;
  return ms >= 0 ? `Còn ${span}` : `Quá hạn ${span}`;
}

/** How urgent a deadline is, for its colour: 'past' | 'soon' (under 2 days) | 'later' */
export function dueTone(dueAt, now = Date.now()) {
  const ms = new Date(dueAt).getTime() - now;
  if (ms < 0) return 'past';
  return ms < 2 * 24 * 3_600_000 ? 'soon' : 'later';
}

export const dueDate = (dueAt) =>
  new Date(dueAt).toLocaleString('vi-VN', { weekday: 'short', hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: 'numeric' });
