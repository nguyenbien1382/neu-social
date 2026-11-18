import { Box, ButtonBase, Typography } from '@mui/material';

/**
 * A compact row for lists inside dialogs: picture, name, optional second line, and something on the right
 * (a button, a checkbox, a chip). With `onClick` the whole row is one button, e.g. to tick a checkbox.
 */
export default function PickRow({ avatar, primary, secondary, action, onClick, selected = false }) {
  const content = (
    <>
      {avatar}
      <Box sx={{ flex: 1, minWidth: 0, textAlign: 'left' }}>
        <Typography variant="body2" noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>{primary}</Typography>
        {secondary && (
          <Typography variant="caption" color="text.secondary" noWrap component="div">{secondary}</Typography>
        )}
      </Box>
      {action && <Box sx={{ flexShrink: 0 }}>{action}</Box>}
    </>
  );
  const sx = {
    display: 'flex', alignItems: 'center', gap: 1.5, width: '100%', px: 1, py: 0.75, borderRadius: 2.5,
    transition: 'background-color 160ms',
    bgcolor: selected ? 'surface.sage' : 'transparent',
  };

  if (onClick) {
    return (
      <ButtonBase onClick={onClick} aria-pressed={selected}
                  sx={{ ...sx, '&:hover': { bgcolor: selected ? 'surface.sageHover' : 'action.hover' } }}>
        {content}
      </ButtonBase>
    );
  }
  return <Box sx={sx}>{content}</Box>;
}
