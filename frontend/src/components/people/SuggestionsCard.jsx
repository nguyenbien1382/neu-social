import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Box, Button, Link, Paper, Skeleton, Stack, Typography } from '@mui/material';
import { Check, UserRoundPlus } from 'lucide-react';
import { useSocialAction, useSuggestions } from '../../hooks/useSocial';

function SuggestionRow({ item, compact }) {
  const { user, reason } = item;
  const action = useSocialAction(user.id);
  const [sent, setSent] = useState(false);

  return (
    <Stack direction="row" spacing={1.25} sx={{ alignItems: 'center', py: compact ? 0.75 : 1 }}>
      <Avatar component={RouterLink} to={`/users/${user.id}`} src={user.avatarUrl ?? undefined}
              alt="" aria-label={`Trang cá nhân của ${user.fullName}`}
              sx={{ width: compact ? 38 : 44, height: compact ? 38 : 44, textDecoration: 'none' }}>
        {user.fullName?.[0]}
      </Avatar>
      <Box sx={{ flex: 1, minWidth: 0 }}>
        <Link component={RouterLink} to={`/users/${user.id}`} color="inherit" underline="hover" noWrap
              sx={{ display: 'block', fontWeight: 600, color: 'secondary.main', fontSize: '0.875rem' }}>
          {user.fullName}
        </Link>
        {reason && <Typography variant="caption" color="text.secondary" noWrap component="div">{reason}</Typography>}
      </Box>
      <Button size="small" variant={sent ? 'text' : 'outlined'} disabled={sent || action.isPending}
              startIcon={sent ? <Check size={15} /> : <UserRoundPlus size={15} />}
              onClick={() => action.mutate('sendRequest', { onSuccess: () => setSent(true) })}
              sx={{ flexShrink: 0 }}>
        {sent ? 'Đã gửi' : 'Kết bạn'}
      </Button>
    </Stack>
  );
}

/**
 * "Có thể bạn biết": people suggested by the backend (mutual friends, same class / major / cohort,
 * new members). Hidden when there is nobody to suggest. compact = narrow column on the home page.
 */
export default function SuggestionsCard({ size = 5, compact = false, title = 'Có thể bạn biết' }) {
  const { data = [], isLoading } = useSuggestions(size);
  if (!isLoading && data.length === 0) return null;

  return (
    <Paper component="section" sx={{ p: 2 }}>
      <Typography variant="subtitle2" component="h2" sx={{ mb: 0.5 }}>{title}</Typography>
      {isLoading && [0, 1, 2].map((i) => <Skeleton key={i} height={44} />)}
      {data.map((item) => <SuggestionRow key={item.user.id} item={item} compact={compact} />)}
    </Paper>
  );
}
