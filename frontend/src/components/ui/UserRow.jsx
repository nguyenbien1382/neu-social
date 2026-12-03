import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Box, Link, Stack, Typography } from '@mui/material';

/**
 * One person in a list (friends, group members, join requests): avatar, name, a line of metadata and
 * optional action buttons. On narrow screens the buttons wrap under the name instead of covering it.
 * badge = something shown right after the name (e.g. a "Quản trị nhóm" chip).
 */
export default function UserRow({ user, secondary, badge, actions }) {
  const to = `/users/${user.id}`;
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', flexWrap: 'wrap', columnGap: 1.5, rowGap: 1,
               px: { xs: 1.5, sm: 2 }, py: 1.25, transition: 'background-color 160ms',
               '&:hover': { bgcolor: 'action.hover' },
               '& + &': { borderTop: 1, borderColor: 'divider' } }}>
      <Avatar component={RouterLink} to={to} src={user.avatarUrl ?? undefined}
              alt="" aria-label={`Trang cá nhân của ${user.fullName}`}
              sx={{ width: 44, height: 44, textDecoration: 'none' }}>
        {user.fullName?.[0]}
      </Avatar>
      <Box sx={{ flex: '1 1 150px', minWidth: 0 }}>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center', minWidth: 0 }}>
          <Link component={RouterLink} to={to} color="inherit" noWrap
                sx={{ fontWeight: 600, color: 'secondary.main', fontSize: '0.9375rem' }}>
            {user.fullName}
          </Link>
          {badge}
        </Stack>
        {secondary && <Typography variant="caption" color="text.secondary" component="div">{secondary}</Typography>}
      </Box>
      {actions && (
        <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap', ml: 'auto' }}>{actions}</Stack>
      )}
    </Box>
  );
}
