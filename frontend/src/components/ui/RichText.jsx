import { Link as RouterLink } from 'react-router-dom';
import { Link, Typography } from '@mui/material';
import { parseRich } from '../../utils/richText';

const LINK_SX = { fontWeight: 600, color: 'primary.dark', overflowWrap: 'anywhere' };

/**
 * Post, comment or share text with mentions linked to profiles and hashtags linked to /hashtags/:tag.
 * Extra props go to the Typography (variant, sx, component...).
 */
export default function RichText({ text, sx, ...props }) {
  if (!text) return null;
  return (
    <Typography sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'break-word', ...sx }} {...props}>
      {parseRich(text).map((part, i) => {
        if (part.type === 'mention') {
          return (
            <Link key={i} component={RouterLink} to={`/users/${part.id}`} underline="hover" sx={LINK_SX}>
              @{part.name}
            </Link>
          );
        }
        if (part.type === 'hashtag') {
          return (
            <Link key={i} component={RouterLink} to={`/hashtags/${encodeURIComponent(part.tag)}`}
                  underline="hover" sx={LINK_SX}>
              #{part.tag}
            </Link>
          );
        }
        return part.text;
      })}
    </Typography>
  );
}
