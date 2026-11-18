import { Link as RouterLink } from 'react-router-dom';
import { Box, Card, CardActionArea, Chip, Stack, Typography } from '@mui/material';
import { FileText, School, Users } from 'lucide-react';
import CourseFollowButton from './CourseFollowButton';

function Stat({ icon: Icon, value, label }) {
  return (
    <Typography variant="caption" color="text.secondary" title={label}
                sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
      <Icon size={14} /> {value} <Box component="span" sx={{ display: { xs: 'inline', sm: 'none', md: 'inline' } }}>{label}</Box>
    </Typography>
  );
}

export default function CourseCard({ course }) {
  return (
    <Card sx={{ height: '100%', display: 'flex', flexDirection: 'column',
                transition: 'box-shadow 160ms, border-color 160ms',
                '&:hover': { boxShadow: 4, borderColor: 'primary.light' } }}>
      <CardActionArea component={RouterLink} to={`/courses/${course.id}`}
                      sx={{ p: 2, flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'stretch',
                            '& .MuiCardActionArea-focusHighlight': { display: 'none' } }}>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 1 }}>
          <Chip size="small" color="primary" label={course.code} sx={{ fontWeight: 700 }} />
          {course.credits != null && (
            <Typography variant="caption" color="text.secondary">{course.credits} tín chỉ</Typography>
          )}
        </Stack>
        <Typography variant="subtitle1" component="h3"
                    sx={{ display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden',
                          overflowWrap: 'anywhere' }}>
          {course.name}
        </Typography>
        {course.faculty && (
          <Typography variant="body2" color="text.secondary" noWrap sx={{ mt: 0.25 }}>{course.faculty.name}</Typography>
        )}
        <Stack direction="row" spacing={1.5} sx={{ mt: 'auto', pt: 1.5 }}>
          <Stat icon={Users} value={course.followerCount} label="theo dõi" />
          <Stat icon={FileText} value={course.postCount} label="bài viết" />
          <Stat icon={School} value={course.groupCount} label="nhóm" />
        </Stack>
      </CardActionArea>
      <Box sx={{ px: 2, pb: 2 }}>
        <CourseFollowButton course={course} size="small" fullWidth />
      </Box>
    </Card>
  );
}
