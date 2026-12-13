import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Box, Card, CardActionArea, Chip, Stack, Typography } from '@mui/material';
import { Globe, Lock, Users } from 'lucide-react';
import { PRIVACY_LABEL } from '../../utils/format';

export default function GroupCard({ group }) {
  const PrivacyIcon = group.privacy === 'PUBLIC' ? Globe : Lock;
  return (
    <Card sx={{ height: '100%', overflow: 'hidden', transition: 'box-shadow 160ms, border-color 160ms, transform 160ms',
                '&:hover': { boxShadow: 4, borderColor: 'primary.light', transform: 'translateY(-2px)' } }}>
      <CardActionArea component={RouterLink} to={`/groups/${group.id}`}
                      sx={{ height: '100%', display: 'flex', flexDirection: 'column', alignItems: 'stretch',
                            '& .MuiCardActionArea-focusHighlight': { display: 'none' } }}>
        {/* Same sage cover as the group page, in miniature */}
        <Box aria-hidden sx={{ height: 52, background: (t) => t.gradients.group }} />
        <Box sx={{ px: 2, pb: 2, flex: 1, display: 'flex', flexDirection: 'column' }}>
          <Avatar variant="rounded" src={group.avatarUrl ?? undefined}
                  sx={{ width: 52, height: 52, mt: '-26px', borderRadius: 3, border: 3, borderColor: 'background.paper' }}>
            {group.name?.[0]}
          </Avatar>
          <Typography variant="subtitle1" component="h3"
                      sx={{ mt: 1, display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical',
                            overflow: 'hidden', overflowWrap: 'anywhere' }}>
            {group.name}
          </Typography>
          <Stack direction="row" spacing={1.5} sx={{ mt: 0.5, mb: 1.5, color: 'text.secondary', alignItems: 'center' }}>
            <Typography variant="caption" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
              <PrivacyIcon size={14} /> {PRIVACY_LABEL[group.privacy]}
            </Typography>
            <Typography variant="caption" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
              <Users size={14} /> {group.memberCount} thành viên
            </Typography>
          </Stack>
          <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.75, mt: 'auto' }}>
            {group.myStatus === 'JOINED' && <Chip size="small" color="primary" label="Đã tham gia" />}
            {group.myStatus === 'PENDING' && <Chip size="small" color="warning" label="Chờ duyệt" />}
            {group.myStatus === 'INVITED' && <Chip size="small" color="info" label="Được mời" />}
            {group.course && <Chip size="small" variant="outlined" label={group.course.code} />}
            {group.major && <Chip size="small" variant="outlined" label={group.major.name} sx={{ maxWidth: '100%' }} />}
            {group.cohort && <Chip size="small" variant="outlined" label={`Khóa ${group.cohort}`} />}
          </Stack>
        </Box>
      </CardActionArea>
    </Card>
  );
}
