import { Link as RouterLink } from 'react-router-dom';
import { Box, ButtonBase, Paper, Stack, Typography } from '@mui/material';
import { CalendarClock } from 'lucide-react';
import { useUpcomingDeadlines } from '../../hooks/useGroups';
import { dueLabel, dueTone } from '../../utils/deadline';

const TONE_COLOR = { past: 'text.secondary', soon: 'warning.main', later: 'primary.dark' };

/** My deadlines across all my groups in the next 30 days. Hidden when there are none. */
export default function UpcomingDeadlines({ limit = 4 }) {
  const { data = [] } = useUpcomingDeadlines();
  if (data.length === 0) return null;

  return (
    <Paper component="section" sx={{ p: 2 }}>
      <Typography variant="subtitle2" component="h2" sx={{ mb: 1 }}>Sắp đến hạn</Typography>
      <Stack spacing={0.25} sx={{ mx: -1 }}>
        {data.slice(0, limit).map((d) => (
          <ButtonBase key={d.id} component={RouterLink} to={`/groups/${d.groupId}?tab=deadlines`}
                      sx={{ justifyContent: 'flex-start', alignItems: 'flex-start', gap: 1.25, p: 1, borderRadius: 2,
                            textAlign: 'left', transition: 'background-color 160ms', '&:hover': { bgcolor: 'action.hover' } }}>
            <Box sx={{ width: 32, height: 32, borderRadius: 2, flexShrink: 0, display: 'grid', placeItems: 'center',
                       bgcolor: 'surface.sage', color: 'primary.dark' }}>
              <CalendarClock size={17} />
            </Box>
            <Box sx={{ minWidth: 0 }}>
              <Typography variant="body2" noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>{d.title}</Typography>
              <Typography variant="caption" color="text.secondary" noWrap component="div">
                <Box component="span" sx={{ color: TONE_COLOR[dueTone(d.dueAt)], fontWeight: 600 }}>{dueLabel(d.dueAt)}</Box>
                {d.group && ` · ${d.group.name}`}
              </Typography>
            </Box>
          </ButtonBase>
        ))}
      </Stack>
    </Paper>
  );
}
