import { useId } from 'react';
import { Box, Button, CircularProgress, Typography } from '@mui/material';
import { CircleAlert, Inbox } from 'lucide-react';
import { getErrorMessage } from '../../utils/errors';

/**
 * The three "nothing to show yet" states, shared by every list and page so they always look the same.
 * compact = inside a card, menu or dialog (less padding, smaller icon).
 */

function StateShell({ icon: Icon, tone = 'neutral', title, description, action, compact = false }) {
  const colors = tone === 'error'
    ? { bgcolor: 'surface.errorSoft', color: 'error.main' }
    : { bgcolor: 'surface.sage', color: 'primary.dark' };
  return (
    <Box role={tone === 'error' ? 'alert' : 'status'}
         sx={{ display: 'flex', flexDirection: 'column', alignItems: 'center', textAlign: 'center',
               px: 3, py: compact ? 3 : 6, gap: 0.5 }}>
      <Box sx={{ width: compact ? 44 : 56, height: compact ? 44 : 56, borderRadius: '50%', display: 'grid',
                 placeItems: 'center', mb: 1, ...colors }}>
        <Icon size={compact ? 22 : 26} />
      </Box>
      {title && <Typography variant="subtitle1">{title}</Typography>}
      {description && (
        <Typography variant="body2" color="text.secondary" sx={{ maxWidth: 380 }}>{description}</Typography>
      )}
      {action && <Box sx={{ mt: 1.5 }}>{action}</Box>}
    </Box>
  );
}

/** Nothing here yet. `icon` is a Lucide icon component. */
export function EmptyState({ icon = Inbox, title, description, action, compact }) {
  return <StateShell icon={icon} title={title} description={description} action={action} compact={compact} />;
}

/** Something failed. Pass the caught `error` (its server message is shown) or a ready `message`. */
export function ErrorState({ error, message, onRetry, compact }) {
  return (
    <StateShell icon={CircleAlert} tone="error" compact={compact}
                title="Không tải được nội dung"
                description={message ?? getErrorMessage(error)}
                action={onRetry && <Button variant="outlined" size="small" onClick={onRetry}>Thử lại</Button>} />
  );
}

/** Centered spinner with an optional line of text. */
export function LoadingState({ label, compact = false, size }) {
  const labelId = useId();
  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 1.5, py: compact ? 3 : 6 }}>
      <CircularProgress
        size={size ?? (compact ? 22 : 30)}
        thickness={4}
        aria-label={label ? undefined : 'Đang tải'}
        aria-labelledby={label ? labelId : undefined}
      />
      {label && <Typography id={labelId} variant="body2" color="text.secondary">{label}</Typography>}
    </Box>
  );
}
