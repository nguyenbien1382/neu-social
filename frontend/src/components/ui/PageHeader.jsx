import { Box, Stack, Typography } from '@mui/material';
import PageTitle from './PageTitle';

/**
 * Title block at the top of a page: title, optional one-line description, optional action on the right.
 * A plain-text title also becomes the browser tab title; pass `documentTitle` when `title` is JSX.
 */
export default function PageHeader({ title, subtitle, action, sx, documentTitle }) {
  const tabTitle = documentTitle ?? (typeof title === 'string' ? title : null);
  return (
    <Stack direction="row" spacing={2}
           sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 2.5, ...sx }}>
      {tabTitle && <PageTitle>{tabTitle}</PageTitle>}
      <Box sx={{ minWidth: 0 }}>
        <Typography variant="h5" component="h1" sx={{ overflowWrap: 'anywhere' }}>{title}</Typography>
        {subtitle && <Typography variant="body2" color="text.secondary" sx={{ mt: 0.25 }}>{subtitle}</Typography>}
      </Box>
      {action && <Box sx={{ flexShrink: 0 }}>{action}</Box>}
    </Stack>
  );
}
