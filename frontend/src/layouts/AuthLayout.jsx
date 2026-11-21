import { Box, Paper, Stack, Typography } from '@mui/material';
import { BookOpen, MessagesSquare, UsersRound } from 'lucide-react';
import BrandMark from '../components/ui/BrandMark';
import PageTitle from '../components/ui/PageTitle';

const HIGHLIGHTS = [
  [UsersRound, 'Nhóm học tập', 'Tham gia nhóm theo học phần, chuyên ngành và khóa của bạn.'],
  [BookOpen, 'Chia sẻ tài liệu', 'Hỏi đáp, trao đổi bài và lưu lại tài liệu hữu ích.'],
  [MessagesSquare, 'Kết nối bạn bè', 'Nhắn tin, theo dõi và cập nhật hoạt động của bạn học.'],
];

/**
 * Shared frame of the login / register / verify / password pages: a navy campus panel on the left
 * (desktop only) and the form card on the cream background. `footer` sits under the form.
 */
export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <Box sx={{ minHeight: '100dvh', display: 'grid', gridTemplateColumns: { xs: '1fr', md: '5fr 6fr' } }}>
      <PageTitle>{title}</PageTitle>
      {/* Brand panel */}
      <Box sx={{ display: { xs: 'none', md: 'flex' }, flexDirection: 'column', justifyContent: 'space-between',
                 position: 'relative', overflow: 'hidden', bgcolor: 'secondary.main', color: 'common.white',
                 p: { md: 5, lg: 7 } }}>
        {/* Soft campus shapes */}
        <Box aria-hidden sx={{ position: 'absolute', width: 420, height: 420, borderRadius: '50%', right: -140,
                               top: -120, bgcolor: 'primary.main', opacity: 0.22 }} />
        <Box aria-hidden sx={{ position: 'absolute', width: 300, height: 300, borderRadius: '50%', left: -110,
                               bottom: -90, bgcolor: 'surface.sage', opacity: 0.1 }} />

        <BrandMark light to={null} size={40} />

        <Box sx={{ position: 'relative', maxWidth: 440 }}>
          <Typography variant="h3" component="p" sx={{ color: 'common.white', mb: 1.5 }}>
            Mạng xã hội dành cho sinh viên NEU
          </Typography>
          <Typography sx={{ color: 'onNavy.secondary', mb: 4 }}>
            Một nơi để học cùng nhau, chia sẻ kiến thức và giữ kết nối với bạn bè trong trường.
          </Typography>
          <Stack spacing={2.5}>
            {HIGHLIGHTS.map(([Icon, heading, text]) => (
              <Stack key={heading} direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
                <Box sx={{ width: 40, height: 40, borderRadius: 2.5, display: 'grid', placeItems: 'center',
                           flexShrink: 0, bgcolor: 'onNavy.selected', color: 'primary.light' }}>
                  <Icon size={20} />
                </Box>
                <Box>
                  <Typography sx={{ fontWeight: 600, color: 'common.white' }}>{heading}</Typography>
                  <Typography variant="body2" sx={{ color: 'onNavy.secondary' }}>{text}</Typography>
                </Box>
              </Stack>
            ))}
          </Stack>
        </Box>

        <Typography variant="caption" sx={{ position: 'relative', color: 'onNavy.muted' }}>
          NEU Social · Mạng xã hội dành cho sinh viên
        </Typography>
      </Box>

      {/* Form */}
      <Box component="main" sx={{ display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
                 px: 2, py: { xs: 4, md: 6 } }}>
        <Box sx={{ display: { xs: 'block', md: 'none' }, mb: 3 }}>
          <BrandMark to={null} size={40} />
        </Box>
        <Paper sx={{ width: '100%', maxWidth: 440, p: { xs: 3, sm: 4 } }}>
          <Typography variant="h5" component="h1">{title}</Typography>
          {subtitle && (
            <Typography variant="body2" color="text.secondary" sx={{ mt: 0.75 }}>{subtitle}</Typography>
          )}
          <Box sx={{ mt: 2.5 }}>{children}</Box>
        </Paper>
        {footer && (
          <Typography variant="body2" color="text.secondary" component="div"
                      sx={{ mt: 2.5, textAlign: 'center', width: '100%', maxWidth: 440 }}>
            {footer}
          </Typography>
        )}
      </Box>
    </Box>
  );
}
