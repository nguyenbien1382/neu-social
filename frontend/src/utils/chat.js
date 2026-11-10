// Emoji offered first when reacting to a message; the "+" button opens the full EmojiPicker
export const QUICK_REACTIONS = ['👍', '❤️', '😆', '😮', '😢', '😡'];

/** One-line text for a message (pinned bar, reply bar). */
export function messageSnippet(m) {
  if (!m) return '';
  if (m.recalled) return 'Tin nhắn đã bị thu hồi';
  if (m.type === 'FILE') return m.file?.fileType === 'IMAGE' ? '[Hình ảnh]' : `[Tệp] ${m.file?.originalName ?? ''}`;
  if (m.type === 'POST') return '[Bài viết]';
  return m.content ?? '';
}

/** Scrolls to a message if it is loaded, and flashes it so the eye finds it. */
export function jumpToMessage(id) {
  const el = document.getElementById(`msg-${id}`);
  if (!el) return false;
  el.scrollIntoView({ behavior: 'smooth', block: 'center' });
  el.animate([{ backgroundColor: 'rgba(25,118,210,0.18)' }, { backgroundColor: 'transparent' }], { duration: 1500 });
  return true;
}
