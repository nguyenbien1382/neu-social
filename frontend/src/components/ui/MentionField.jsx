import { useId, useRef, useState } from 'react';
import { Avatar, ClickAwayListener, MenuItem, Paper, Popper, TextField, Typography } from '@mui/material';
import { useAllFriends } from '../../hooks/useSocial';
import { fold } from '../../utils/richText';

const MAX_SUGGESTIONS = 6;
// "@" at the start or after a space, then up to 30 characters of a name (names have spaces)
const TRIGGER = /(?:^|\s)@([^\s@][^@\n]{0,29}|)$/u;

/**
 * A TextField where typing "@" and part of a friend's name offers those friends; picking one writes
 * "@Full Name " and remembers who it was. `mention` comes from useMentionText. Arrow keys, Enter and
 * Tab work in the list; other keys go to the caller's onKeyDown as usual.
 */
export default function MentionField({ mention, inputRef: outerRef, onKeyDown, slotProps, ...props }) {
  const listboxId = useId();
  const ownRef = useRef(null);
  const inputRef = outerRef ?? ownRef;
  const [anchorEl, setAnchorEl] = useState(null);     // the text box, to place the list under it
  const [query, setQuery] = useState(null);            // text after "@", or null when not mentioning
  const [active, setActive] = useState(0);
  const { data: friends = [] } = useAllFriends(query !== null);

  const matches = query === null ? [] : friends
    .filter((u) => fold(u.fullName).includes(fold(query.trim())))
    .slice(0, MAX_SUGGESTIONS);
  const open = matches.length > 0;
  const activeIndex = open ? Math.min(active, matches.length - 1) : 0;

  const detect = (text, caret) => {
    const m = TRIGGER.exec(text.slice(0, caret));
    setQuery(m ? m[1] : null);
    setActive(0);
  };

  const pick = (user) => {
    if (!user || query === null) return;
    const el = inputRef.current;
    const caret = el?.selectionStart ?? mention.value.length;
    const at = caret - query.length - 1;                 // where the "@" is
    if (at < 0) { setQuery(null); return; }
    const inserted = `@${user.fullName} `;
    mention.setValue(mention.value.slice(0, at) + inserted + mention.value.slice(caret));
    mention.addMention({ name: user.fullName, id: user.id });
    setQuery(null);
    requestAnimationFrame(() => {
      el?.focus();
      el?.setSelectionRange(at + inserted.length, at + inserted.length);
    });
  };

  const handleKeyDown = (e) => {
    if (open) {
      if (e.key === 'ArrowDown') { e.preventDefault(); setActive((i) => (i + 1) % matches.length); return; }
      if (e.key === 'ArrowUp') { e.preventDefault(); setActive((i) => (i - 1 + matches.length) % matches.length); return; }
      if (e.key === 'Enter' || e.key === 'Tab') {
        if (e.nativeEvent.isComposing || e.keyCode === 229) return;
        e.preventDefault();
        pick(matches[activeIndex]);
        return;
      }
      if (e.key === 'Escape') { e.stopPropagation(); setQuery(null); return; }
    }
    onKeyDown?.(e);
  };

  return (
    <>
      <TextField
        {...props}
        ref={setAnchorEl}
        inputRef={inputRef}
        value={mention.value}
        onChange={(e) => {
          mention.setValue(e.target.value);
          detect(e.target.value, e.target.selectionStart);
        }}
        onKeyDown={handleKeyDown}
        onClick={(e) => detect(e.target.value, e.target.selectionStart)}
        onBlur={() => setQuery(null)}
        slotProps={{
          ...slotProps,
          htmlInput: {
            ...slotProps?.htmlInput,
            role: 'combobox',
            'aria-haspopup': 'listbox',
            'aria-expanded': open,
            'aria-controls': open ? listboxId : undefined,
            'aria-activedescendant': open && matches[activeIndex] ? `${listboxId}-opt-${matches[activeIndex].id}` : undefined,
          },
        }}
      />
      <Popper open={open && Boolean(anchorEl)} anchorEl={anchorEl} placement="bottom-start"
              sx={{ zIndex: (t) => t.zIndex.modal + 1, width: anchorEl?.offsetWidth, maxWidth: 360 }}>
        <ClickAwayListener onClickAway={() => setQuery(null)}>
          <Paper id={listboxId} elevation={6} role="listbox" aria-label="Gợi ý nhắc tên" sx={{ mt: 0.5, py: 0.5 }}>
            <Typography variant="caption" color="text.secondary" sx={{ px: 1.5, display: 'block' }}>
              Nhắc đến bạn bè
            </Typography>
            {matches.map((u, i) => (
              <MenuItem key={u.id} id={`${listboxId}-opt-${u.id}`} selected={i === activeIndex} role="option" aria-selected={i === activeIndex}
                        // mousedown, not click: a click would blur the text box first and close the list
                        onMouseDown={(e) => { e.preventDefault(); pick(u); }}
                        sx={{ gap: 1.25, py: 0.75 }}>
                <Avatar src={u.avatarUrl ?? undefined} sx={{ width: 28, height: 28, fontSize: 14 }}>
                  {u.fullName?.[0]}
                </Avatar>
                <Typography variant="body2" noWrap>{u.fullName}</Typography>
              </MenuItem>
            ))}
          </Paper>
        </ClickAwayListener>
      </Popper>
    </>
  );
}
