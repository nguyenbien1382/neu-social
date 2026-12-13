/**
 * Mentions and hashtags inside post, comment and share text.
 *
 *   mention:  @[Full Name](userId)   stored in the content, shown as a link to the profile
 *   hashtag:  #word                   letters (Vietnamese too), digits, "_"; numbers-only tags are not tags
 *
 * Text boxes show mentions as plain "@Full Name" and turn them back into markup on submit
 * (toMarkup), using the list of people picked from the suggestion menu.
 */

const MENTION = /@\[([^\]\n]+)\]\((\d+)\)/g;
// "#" at the start or after something that is not a letter/digit, so "C#" or "abc#1" are left alone
const HASHTAG = /(^|[^\p{L}\p{N}_&])#([\p{L}\p{N}_]+)/gu;
const WORD_CHAR = '[\\p{L}\\p{N}_]';

/** Splits text into [{ type: 'text', text } | { type: 'mention', name, id } | { type: 'hashtag', tag }] */
export function parseRich(text) {
  if (!text) return [];
  const parts = [];
  let last = 0;
  for (const m of text.matchAll(MENTION)) {
    if (m.index > last) parts.push(...parseHashtags(text.slice(last, m.index)));
    parts.push({ type: 'mention', name: m[1], id: Number(m[2]) });
    last = m.index + m[0].length;
  }
  if (last < text.length) parts.push(...parseHashtags(text.slice(last)));
  return parts;
}

function parseHashtags(text) {
  const parts = [];
  let last = 0;
  for (const m of text.matchAll(HASHTAG)) {
    const start = m.index + m[1].length;            // skip the character before "#"
    if (/^\d+$/.test(m[2])) continue;               // "#2024" is just a number
    if (start > last) parts.push({ type: 'text', text: text.slice(last, start) });
    parts.push({ type: 'hashtag', tag: m[2] });
    last = start + 1 + m[2].length;
  }
  if (last < text.length) parts.push({ type: 'text', text: text.slice(last) });
  return parts;
}

/** Mention markup -> "@Name", for previews and notifications that show plain text. */
export const stripMarkup = (text) => (text ? text.replace(MENTION, '@$1') : text);

/** Text from the server -> what the text box shows, plus the people mentioned in it. */
export function toEditable(text) {
  const mentions = [];
  const plain = (text ?? '').replace(MENTION, (_, name, id) => {
    mentions.push({ name, id: Number(id) });
    return `@${name}`;
  });
  return { plain, mentions };
}

const escapeRegex = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/** What the text box shows -> text to send: every "@Name" of a picked person becomes "@[Name](id)". */
export function toMarkup(plain, mentions) {
  if (!mentions?.length || !plain) return plain;
  const ids = new Map(mentions.map((m) => [m.name, m.id]));
  // Longest names first, so "@Nguyễn Văn An" wins over "@Nguyễn Văn"
  const names = [...ids.keys()].sort((a, b) => b.length - a.length).map(escapeRegex);
  const pattern = new RegExp(`@(${names.join('|')})(?!${WORD_CHAR})`, 'gu');
  return plain.replace(pattern, (_, name) => `@[${name}](${ids.get(name)})`);
}

const safeSlice = (text, end) => {
  if (end <= 0) return '';
  // Avoid cutting a UTF-16 surrogate pair (e.g. emoji) in half
  const code = text.charCodeAt(end - 1);
  return text.slice(0, code >= 0xD800 && code <= 0xDBFF ? end - 1 : end);
};

/**
 * The first `limit` characters of rich text, never cutting a mention in half. Returns null when the
 * text is already short enough.
 */
export function truncateRich(text, limit) {
  if (!text || stripMarkup(text).length <= limit) return null;
  let budget = limit;                               // characters the reader will still see
  let last = 0;
  for (const m of text.matchAll(MENTION)) {
    const before = m.index - last;
    if (before >= budget) return `${safeSlice(text, last + budget)}…`;
    budget -= before;
    // A mention is kept whole even if it goes a little past the limit
    budget -= m[1].length + 1;
    last = m.index + m[0].length;
    if (budget <= 0) return `${text.slice(0, last)}…`;
  }
  return `${safeSlice(text, last + budget)}…`;
}

/** Lower case, no Vietnamese accents: "Đức Anh" -> "duc anh". For matching names while typing. */
export const fold = (s) =>
  (s ?? '').normalize('NFD').replace(/\p{Diacritic}/gu, '').replace(/đ/g, 'd').replace(/Đ/g, 'd').toLowerCase();
