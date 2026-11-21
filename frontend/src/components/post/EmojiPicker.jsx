import { Box, ButtonBase, Popover } from '@mui/material';
import { EMOJIS } from '../../utils/emojis';

/** A popover grid of emoji. `anchorEl` opens it; `onPick(emoji)` is called with the chosen one. */
export default function EmojiPicker({ anchorEl, onClose, onPick }) {
  return (
    <Popover open={Boolean(anchorEl)} anchorEl={anchorEl} onClose={onClose}
             anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}>
      {/* Eight columns that shrink on narrow phones, and a scroll area instead of a very tall popover */}
      <Box role="group" aria-label="Chọn biểu tượng cảm xúc"
           sx={{ p: 1, display: 'grid', gridTemplateColumns: 'repeat(8, minmax(0, 36px))', gap: 0.25,
                 maxWidth: 'calc(100dvw - 32px)', maxHeight: 264, overflowY: 'auto' }}>
        {EMOJIS.map((emoji) => (
          <ButtonBase key={emoji} onClick={() => onPick(emoji)} aria-label={emoji}
                      sx={{ fontSize: 22, aspectRatio: '1', borderRadius: 2,
                            transition: 'background-color 160ms, transform 160ms',
                            '&:hover': { bgcolor: 'surface.sage' },
                            '@media (prefers-reduced-motion: no-preference)': {
                              '&:hover': { transform: 'scale(1.15)' },
                            } }}>
            {emoji}
          </ButtonBase>
        ))}
      </Box>
    </Popover>
  );
}
