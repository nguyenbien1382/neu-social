import { useState } from 'react';
import { toEditable, toMarkup } from '../utils/richText';

/**
 * State for a text box with @mentions (see MentionField). `value` is what the box shows ("@Name"),
 * `markup()` is what to send ("@[Name](id)"). `initial` may contain markup, e.g. when editing.
 */
export function useMentionText(initial = '', initialMentions = []) {
  const [start] = useState(() => {
    const editable = toEditable(initial);
    return { plain: editable.plain, mentions: [...editable.mentions, ...initialMentions] };
  });
  const [value, setValue] = useState(start.plain);
  const [mentions, setMentions] = useState(start.mentions);

  return {
    value,
    setValue,
    mentions,
    addMention: (m) => setMentions((cur) => [...cur.filter((x) => x.name !== m.name), m]),
    markup: () => toMarkup(value, mentions),
    reset: () => { setValue(''); setMentions([]); },
  };
}
