import { Button } from '@mui/material';
import { BellPlus, Check } from 'lucide-react';
import { useToggleFollowCourse } from '../../hooks/useCourse';

/** Follow / unfollow a course. Following adds its public posts to the home feed. */
export default function CourseFollowButton({ course, size = 'medium', fullWidth = false }) {
  const follow = useToggleFollowCourse();
  const following = course.followedByMe;
  return (
    <Button size={size} fullWidth={fullWidth} variant={following ? 'outlined' : 'contained'}
            startIcon={following ? <Check size={16} /> : <BellPlus size={16} />}
            disabled={follow.isPending} aria-pressed={following}
            onClick={(e) => { e.preventDefault(); e.stopPropagation(); follow.mutate(course); }}>
      {following ? 'Đang theo dõi' : 'Theo dõi'}
    </Button>
  );
}
