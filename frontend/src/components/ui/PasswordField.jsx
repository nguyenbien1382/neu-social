import { useId, useState } from 'react';
import { Box, IconButton, InputAdornment, TextField } from '@mui/material';
import { Eye, EyeOff } from 'lucide-react';

const SR_ONLY_SX = {
  position: 'absolute',
  clipPath: 'inset(50%)',
  overflow: 'hidden',
  width: 1,
  height: 1,
  margin: -1,
  padding: 0,
  border: 0,
  whiteSpace: 'nowrap',
};

/**
 * Password TextField with an accessible Show/Hide toggle button (`aria-pressed`).
 * Keeps a constant accessible name ("Hiện mật khẩu") because `aria-pressed` communicates state.
 */
export default function PasswordField({ slotProps, ...props }) {
  const [visible, setVisible] = useState(false);
  const warningId = useId();

  return (
    <TextField
      {...props}
      type={visible ? 'text' : 'password'}
      slotProps={{
        ...slotProps,
        input: {
          ...slotProps?.input,
          endAdornment: (
            <InputAdornment position="end">
              <IconButton
                type="button"
                size="small"
                edge="end"
                aria-label="Hiện mật khẩu"
                aria-pressed={visible}
                aria-describedby={warningId}
                onClick={() => setVisible((v) => !v)}
              >
                {visible ? <EyeOff size={18} /> : <Eye size={18} />}
              </IconButton>
              <Box component="span" id={warningId} sx={SR_ONLY_SX}>
                Cảnh báo: thao tác này sẽ hiển thị mật khẩu của bạn trên màn hình.
              </Box>
            </InputAdornment>
          ),
        },
      }}
    />
  );
}
