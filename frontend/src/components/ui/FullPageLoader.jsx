import { Box, CircularProgress } from '@mui/material';
import BrandMark from './BrandMark';

/** Whole-screen wait: while checking who is logged in, or while a page's code is being downloaded. */
export default function FullPageLoader() {
  return (
    <Box role="status" aria-label="Đang tải"
         sx={{ minHeight: '100dvh', display: 'flex', flexDirection: 'column', alignItems: 'center',
               justifyContent: 'center', gap: 3 }}>
      <BrandMark to={null} size={44} />
      <CircularProgress size={26} thickness={4} />
    </Box>
  );
}
