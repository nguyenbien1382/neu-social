import { Link as RouterLink } from 'react-router-dom';
import { Avatar, Card, CardActionArea, CardContent, Chip, Stack, Typography } from '@mui/material';
import { PRIVACY_LABEL } from '../../utils/format';

export default function GroupCard({ group }) {
  return (
    <Card variant="outlined" sx={{ height: '100%' }}>
      <CardActionArea component={RouterLink} to={`/groups/${group.id}`} sx={{ height: '100%' }}>
        <CardContent>
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 1 }}>
            <Avatar variant="rounded" src={group.avatarUrl ?? undefined} sx={{ width: 48, height: 48 }}>
              {group.name[0]}
            </Avatar>
            <Typography sx={{ fontWeight: 600, display: '-webkit-box', WebkitLineClamp: 2,
                                               WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
              {group.name}
            </Typography>
          </Stack>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
            {PRIVACY_LABEL[group.privacy]} · {group.memberCount} thành viên
          </Typography>
          <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.5 }}>
            {group.course && <Chip size="small" variant="outlined" label={group.course.code} />}
            {group.major && <Chip size="small" variant="outlined" label={group.major.name} />}
            {group.cohort && <Chip size="small" variant="outlined" label={`Khóa ${group.cohort}`} />}
            {group.myStatus === 'JOINED' && <Chip size="small" color="primary" label="Đã tham gia" />}
            {group.myStatus === 'PENDING' && <Chip size="small" color="warning" label="Chờ duyệt" />}
          </Stack>
        </CardContent>
      </CardActionArea>
    </Card>
  );
}
