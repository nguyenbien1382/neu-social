import { Box, ButtonBase, Popover } from '@mui/material';
import { EMOJIS } from '../../utils/emojis';

/** A popover grid of emoji. `anchorEl` opens it; `onPick(emoji)` is called with the chosen one. */
export default function EmojiPicker({ anchorEl, onClose, onPick }) {
  return (
    <Popover open={Boolean(anchorEl)} anchorEl={anchorEl} onClose={onClose}
             anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}>
      <Box sx={{ p: 1, display: 'grid', gridTemplateColumns: 'repeat(8, 1fr)', gap: 0.25, maxWidth: 300 }}>
        {EMOJIS.map((emoji) => (
          <ButtonBase key={emoji} onClick={() => onPick(emoji)}
                      sx={{ fontSize: 22, width: 34, height: 34, borderRadius: 1,
                            '&:hover': { bgcolor: 'action.hover' } }}>
            {emoji}
          </ButtonBase>
        ))}
      </Box>
    </Popover>
  );
}
