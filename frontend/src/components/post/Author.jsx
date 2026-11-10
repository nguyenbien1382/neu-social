import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Link } from '@mui/material';
import NoAccountsIcon from '@mui/icons-material/NoAccounts';

// An anonymous author comes back from the API as a placeholder with no id, so there is nothing to link to.

export function AuthorAvatar({ author, anonymous, sx }) {
  if (anonymous) {
    return (
      <Avatar sx={{ bgcolor: 'grey.500', ...sx }}>
        <NoAccountsIcon fontSize="inherit" />
      </Avatar>
    );
  }
  return (
    <Avatar component={RouterLink} to={`/users/${author.id}`} src={author.avatarUrl ?? undefined}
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
