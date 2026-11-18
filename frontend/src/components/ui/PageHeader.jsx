import { Box, Stack, Typography } from '@mui/material';

/** Title block at the top of a page: title, optional one-line description, optional action on the right. */
export default function PageHeader({ title, subtitle, action, sx }) {
  return (
    <Stack direction="row" spacing={2}
           sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 2.5, ...sx }}>
      <Box sx={{ minWidth: 0 }}>
        <Typography variant="h5" component="h1" sx={{ overflowWrap: 'anywhere' }}>{title}</Typography>
        {subtitle && <Typography variant="body2" color="text.secondary" sx={{ mt: 0.25 }}>{subtitle}</Typography>}
      </Box>
      {action && <Box sx={{ flexShrink: 0 }}>{action}</Box>}
    </Stack>
  );
}
