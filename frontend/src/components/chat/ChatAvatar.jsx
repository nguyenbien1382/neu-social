import { Avatar, Box } from '@mui/material';

/**
 * A conversation's picture. A direct chat shows the other person; a group shows its own picture if it has one,
 * otherwise up to 3 small member circles, so a group never looks like a single person.
 */
export default function ChatAvatar({ conversation, size = 40 }) {
  const { type, avatarUrl, name, memberPreviews = [] } = conversation;

  if (type !== 'GROUP' || avatarUrl || memberPreviews.length === 0) {
    return (
      <Avatar src={avatarUrl || undefined} sx={{ width: size, height: size }}>
        {name?.[0]}
      </Avatar>
    );
  }

  const members = memberPreviews.slice(0, 3);
  const small = Math.round(size * (members.length === 1 ? 0.75 : 0.6));
  // Positions inside the square: two diagonal circles, or a triangle of three
  const spots = members.length === 3
    ? [{ top: 0, left: (size - small) / 2 }, { bottom: 0, left: 0 }, { bottom: 0, right: 0 }]
    : members.length === 2
      ? [{ top: 0, left: 0 }, { bottom: 0, right: 0 }]
      : [{ top: (size - small) / 2, left: (size - small) / 2 }];

  return (
    <Box sx={{ position: 'relative', width: size, height: size, flexShrink: 0 }}>
      {members.map((m, i) => (
        <Avatar key={m.id ?? i} src={m.avatarUrl || undefined}
                sx={{ position: 'absolute', ...spots[i], width: small, height: small, fontSize: small / 2,
                      border: 2, borderColor: 'background.paper' }}>
          {m.fullName?.[0]}
        </Avatar>
      ))}
    </Box>
  );
}
