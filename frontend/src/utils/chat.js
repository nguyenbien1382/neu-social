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

let currentJumpId = 0;

function scrollIntoViewAsync(element, options, scroller) {
  const result = element.scrollIntoView(options);

  // Feature detect: in supporting browsers, scrollIntoView() returns a Promise
  if (result instanceof Promise) {
    return result;
  }

  // Fallback for browsers where scrollIntoView() returns undefined
  return new Promise((resolve) => {
    const target = scroller ?? window;
    let timeoutId;

    const finish = () => {
      clearTimeout(timeoutId);
      target.removeEventListener('scrollend', finish);
      target.removeEventListener('scroll', onScroll);
      resolve();
    };

    const onScroll = () => {
      clearTimeout(timeoutId);
      timeoutId = setTimeout(finish, 100);
    };

    target.addEventListener('scrollend', finish, { once: true });
    target.addEventListener('scroll', onScroll, { passive: true });
    timeoutId = setTimeout(finish, 100);
  });
}

async function scrollAndHighlight(el) {
  const jumpId = ++currentJumpId;
  const reducedMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
  await scrollIntoViewAsync(
    el,
    { behavior: reducedMotion ? 'instant' : 'smooth', block: 'center' },
    el.parentElement,
  );
  if (jumpId !== currentJumpId) return;

  el.animate(
    [{ backgroundColor: 'rgba(42, 157, 143, 0.22)' }, { backgroundColor: 'transparent' }],
    { duration: reducedMotion ? 600 : 1500 },
  );
}

/** Scrolls to a message if it is loaded, and flashes it once scrolling settles. */
export function jumpToMessage(id) {
  const el = document.getElementById(`msg-${id}`);
  if (!el) return false;
  void scrollAndHighlight(el);
  return true;
}
