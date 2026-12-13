import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Box, Button, ButtonBase, Paper, Skeleton, Stack, Typography } from '@mui/material';
import { ArrowUpRight, Compass, UserRoundPlus } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useMyGroups } from '../../hooks/useGroups';
import { useIncomingCount } from '../../hooks/useSocial';
import SuggestionsCard from '../people/SuggestionsCard';
import TrendingHashtags from './TrendingHashtags';
import UpcomingDeadlines from './UpcomingDeadlines';

const MAX_GROUPS = 5;

function greeting() {
  const hour = new Date().getHours();
  if (hour < 11) return 'Chào buổi sáng';
  if (hour < 14) return 'Chào buổi trưa';
  if (hour < 18) return 'Chào buổi chiều';
  return 'Chào buổi tối';
}

function RailCard({ title, action, children }) {
  return (
    <Paper component="section" sx={{ p: 2 }}>
      <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 1.25 }}>
        <Typography variant="subtitle2" component="h2">{title}</Typography>
        {action}
      </Stack>
      {children}
    </Paper>
  );
}

/** Right-hand column of the home page (large screens only): who you are, your groups, pending requests. */
export default function HomeRail() {
  const { user } = useAuth();
  const groupsQuery = useMyGroups('JOINED');
  const { data: incomingCount = 0 } = useIncomingCount();
  const groups = groupsQuery.data?.pages[0]?.items.slice(0, MAX_GROUPS) ?? [];
  const firstName = user?.fullName?.trim().split(' ').pop() ?? '';

  return (
    // Scrolls on its own when it is taller than the screen, so the lower cards stay reachable
    <Stack component="aside" spacing={2} aria-label="Lối tắt"
           sx={{ display: { xs: 'none', lg: 'flex' }, width: 300, flexShrink: 0, position: 'sticky', top: 88,
                 maxHeight: 'calc(100dvh - 104px)', overflowY: 'auto', pb: 1, '& > *': { flexShrink: 0 } }}>
      {/* Welcome */}
      <Paper sx={{ p: 2, bgcolor: 'secondary.main', color: 'common.white', border: 'none', position: 'relative',
                   overflow: 'hidden' }}>
        <Box aria-hidden sx={{ position: 'absolute', width: 140, height: 140, borderRadius: '50%', right: -50,
                               top: -60, bgcolor: 'primary.main', opacity: 0.35 }} />
        <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', position: 'relative' }}>
          <Avatar component={RouterLink} to={user ? `/users/${user.id}` : '/'} src={user?.avatarUrl ?? undefined}
                  alt="" aria-label={`Trang cá nhân của ${user?.fullName ?? ''}`}
                  sx={{ width: 46, height: 46, textDecoration: 'none', border: 2, borderColor: 'onNavy.muted' }}>
            {user?.fullName?.[0]}
          </Avatar>
          <Box sx={{ minWidth: 0 }}>
            <Typography variant="caption" sx={{ color: 'onNavy.secondary' }}>{greeting()},</Typography>
            <Typography noWrap sx={{ fontWeight: 700, fontSize: '1.0625rem', lineHeight: 1.3 }}>{firstName}</Typography>
          </Box>
        </Stack>
        <Typography variant="body2" sx={{ mt: 1.5, color: 'onNavy.secondary', position: 'relative' }}>
          Hôm nay bạn muốn chia sẻ hay hỏi điều gì với mọi người?
        </Typography>
      </Paper>

      {incomingCount > 0 && (
        <Paper component={RouterLink} to="/friends?tab=incoming"
               sx={{ p: 1.5, display: 'flex', alignItems: 'center', gap: 1.5, textDecoration: 'none',
                     color: 'inherit', bgcolor: 'surface.sage', borderColor: 'transparent',
                     transition: 'background-color 160ms', '&:hover': { bgcolor: 'surface.sageHover' } }}>
          <Box sx={{ width: 38, height: 38, borderRadius: '50%', display: 'grid', placeItems: 'center',
                     bgcolor: 'background.paper', color: 'primary.dark', flexShrink: 0 }}>
            <UserRoundPlus size={19} />
          </Box>
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography variant="subtitle2">{incomingCount} lời mời kết bạn</Typography>
            <Typography variant="caption" color="text.secondary">Đang chờ bạn phản hồi</Typography>
          </Box>
          <ArrowUpRight size={18} />
        </Paper>
      )}

      <UpcomingDeadlines />

      <RailCard title="Nhóm của bạn"
                action={groups.length > 0 && (
                  <Button size="small" component={RouterLink} to="/groups?tab=joined" sx={{ mr: -1 }}>Tất cả</Button>
                )}>
        {groupsQuery.isLoading && (
          <Stack spacing={1.25}>
            {[0, 1, 2].map((i) => (
              <Stack key={i} direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
                <Skeleton variant="rounded" width={38} height={38} />
                <Box sx={{ flex: 1 }}><Skeleton width="70%" /><Skeleton width="40%" height={14} /></Box>
              </Stack>
            ))}
          </Stack>
        )}

        {!groupsQuery.isLoading && groups.length === 0 && (
          <>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
              Tham gia nhóm theo học phần hoặc chuyên ngành để học cùng bạn bè.
            </Typography>
            <Button fullWidth variant="outlined" component={RouterLink} to="/groups"
                    startIcon={<Compass size={17} />}>
              Khám phá nhóm
            </Button>
          </>
        )}

        <Stack spacing={0.25} sx={{ mx: -1 }}>
          {groups.map((g) => (
            <ButtonBase key={g.id} component={RouterLink} to={`/groups/${g.id}`}
                        sx={{ justifyContent: 'flex-start', gap: 1.5, p: 1, borderRadius: 2, textAlign: 'left',
                              transition: 'background-color 160ms', '&:hover': { bgcolor: 'action.hover' } }}>
              <Avatar variant="rounded" src={g.avatarUrl ?? undefined} sx={{ width: 38, height: 38, borderRadius: 2.5 }}>
                {g.name?.[0]}
              </Avatar>
              <Box sx={{ minWidth: 0 }}>
                <Typography variant="body2" noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>{g.name}</Typography>
                <Typography variant="caption" color="text.secondary">{g.memberCount} thành viên</Typography>
              </Box>
            </ButtonBase>
          ))}
        </Stack>
      </RailCard>

      <SuggestionsCard compact />
      <TrendingHashtags limit={6} />
    </Stack>
  );
}
