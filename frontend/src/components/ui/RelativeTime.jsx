import { formatRelative } from '../../utils/time';

const FULL = { weekday: 'long', hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: 'numeric' };

/** "3 giờ trước", with the exact date and time on hover (and for screen readers / search engines). */
export default function RelativeTime({ value }) {
  if (!value) return null;
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return null;
  return (
    <time dateTime={date.toISOString()} title={date.toLocaleString('vi-VN', FULL)}>
      {formatRelative(value)}
    </time>
  );
}
