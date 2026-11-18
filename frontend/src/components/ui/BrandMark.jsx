import { Link as RouterLink } from 'react-router-dom';
import { Box, Typography } from '@mui/material';
import { GraduationCap } from 'lucide-react';

/**
 * The NEU Social logo: a teal tile with a graduation cap, optionally followed by the name.
 * light = for dark (navy) backgrounds. to = where it links, or null for a plain logo.
 */
export default function BrandMark({ size = 36, withText = true, hideTextOnMobile = false, light = false, to = '/' }) {
  const linkProps = to ? { component: RouterLink, to, 'aria-label': 'NEU Social - Trang chủ' } : {};
  return (
    <Box {...linkProps}
         sx={{ display: 'inline-flex', alignItems: 'center', gap: 1.25, textDecoration: 'none', flexShrink: 0,
               borderRadius: 2, color: light ? 'common.white' : 'secondary.main' }}>
      <Box sx={{ width: size, height: size, borderRadius: `${Math.round(size * 0.28)}px`, display: 'grid',
                 placeItems: 'center', color: 'common.white',
                 bgcolor: light ? 'primary.main' : 'primary.dark' }}>
        <GraduationCap size={Math.round(size * 0.58)} />
      </Box>
      {withText && (
        <Typography component="span"
                    sx={{ display: hideTextOnMobile ? { xs: 'none', sm: 'block' } : 'block', color: 'inherit',
                          fontWeight: 800, fontSize: size * 0.5, letterSpacing: '-0.02em', lineHeight: 1 }}>
          NEU <Box component="span" sx={{ color: light ? 'primary.light' : 'primary.dark' }}>Social</Box>
        </Typography>
      )}
    </Box>
  );
}
