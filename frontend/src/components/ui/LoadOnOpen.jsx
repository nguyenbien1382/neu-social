import { Suspense, useState } from 'react';

/**
 * Renders its children (usually a React.lazy dialog) only once `open` has been true, then keeps them
 * mounted so the dialog can play its closing animation. Until then the dialog's code isn't even
 * downloaded, which keeps it out of the first page load.
 */
export default function LoadOnOpen({ open, children }) {
  const [opened, setOpened] = useState(open);
  // Adjusting state while rendering (instead of in an effect) avoids rendering once without the dialog
  if (open && !opened) setOpened(true);
  return opened ? <Suspense fallback={null}>{children}</Suspense> : null;
}
