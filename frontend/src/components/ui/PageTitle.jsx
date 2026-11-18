import { useEffect } from 'react';

/**
 * Sets the browser tab title: "Nhóm học tập · NEU Social". Set from an effect rather than with a
 * hoisted <title>, because index.html already has a <title> and the browser uses the first one in <head>.
 * Render one per page.
 */
export default function PageTitle({ children }) {
  const text = typeof children === 'string' ? children.trim() : '';
  useEffect(() => {
    document.title = text ? `${text} · NEU Social` : 'NEU Social';
  }, [text]);
  return null;
}
