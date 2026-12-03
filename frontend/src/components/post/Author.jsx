import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Link } from '@mui/material';
import { VenetianMask } from 'lucide-react';

// An anonymous author comes back from the API as a placeholder with no id, so there is nothing to link to.

export function AuthorAvatar({ author, anonymous, sx }) {
  if (anonymous) {
    return (
      <Avatar aria-label="Ẩn danh" sx={{ bgcolor: 'secondary.light', color: 'common.white', ...sx }}>
        {/* 55% of the avatar, whatever size the caller asks for */}
        <VenetianMask style={{ width: '55%', height: '55%' }} />
      </Avatar>
    );
  }
  return (
    <Avatar component={RouterLink} to={`/users/${author.id}`} src={author.avatarUrl ?? undefined}
            alt="" aria-label={`Trang cá nhân của ${author.fullName}`}
            sx={{ textDecoration: 'none', ...sx }}>
      {author.fullName?.[0]}
    </Avatar>
  );
}

/** The author's name: a link to their profile, or plain text when anonymous. Extra props go to the Link. */
export function AuthorLink({ author, anonymous, ...linkProps }) {
  if (anonymous) {
    return (
      <Link component="span" underline="none" color="inherit" {...linkProps}>
        {author.fullName}
      </Link>
    );
  }
  return (
    <Link component={RouterLink} to={`/users/${author.id}`} color="inherit" underline="hover" {...linkProps}>
      {author.fullName}
    </Link>
  );
}
