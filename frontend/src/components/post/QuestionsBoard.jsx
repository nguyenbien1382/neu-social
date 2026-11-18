import { useState } from 'react';
import { Autocomplete, Button, Paper, Stack, Tab, Tabs, TextField } from '@mui/material';
import { CircleHelp } from 'lucide-react';
import { useCourses, useQuestions } from '../../hooks/usePosts';
import PostList from './PostList';
import PostComposerDialog from './PostComposerDialog';

const STATUSES = [
  ['ALL', 'Tất cả', 'Chưa có câu hỏi nào.'],
  ['UNANSWERED', 'Chưa có ai trả lời', 'Mọi câu hỏi đều đã có người trả lời.'],
  ['UNSOLVED', 'Chưa giải quyết', 'Không có câu hỏi nào đang chờ câu trả lời được chọn.'],
  ['SOLVED', 'Đã giải quyết', 'Chưa có câu hỏi nào được giải quyết.'],
];

/**
 * QUESTION posts, filtered by status and course. With `courseId` the course is fixed (course page);
 * without it a course picker is shown (the Q&A page).
 */
export default function QuestionsBoard({ courseId: fixedCourseId }) {
  const { data: courses = [] } = useCourses();
  const [status, setStatus] = useState('ALL');
  const [pickedCourse, setPickedCourse] = useState(null);
  const [asking, setAsking] = useState(false);
  const courseId = fixedCourseId ?? pickedCourse ?? undefined;
  const query = useQuestions({ status, ...(courseId && { courseId }) });

  return (
    <Stack spacing={2}>
      <Paper sx={{ px: 0.5 }}>
        <Tabs value={status} onChange={(_, v) => setStatus(v)} variant="scrollable" allowScrollButtonsMobile
              aria-label="Lọc câu hỏi theo trạng thái">
          {STATUSES.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
        </Tabs>
      </Paper>
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} sx={{ alignItems: { sm: 'center' } }}>
        {!fixedCourseId && (
          <Autocomplete size="small" options={courses} sx={{ flex: 1, minWidth: 0 }}
                        getOptionLabel={(c) => `${c.code} - ${c.name}`}
                        value={courses.find((c) => c.id === pickedCourse) ?? null}
                        onChange={(_, c) => setPickedCourse(c?.id ?? null)}
                        renderInput={(params) => <TextField {...params} label="Lọc theo học phần" />} />
        )}
        <Button variant="contained" startIcon={<CircleHelp size={18} />} onClick={() => setAsking(true)}
                sx={{ ml: { sm: 'auto' }, flexShrink: 0 }}>
          Đặt câu hỏi
        </Button>
      </Stack>
      <PostList key={`${status}-${courseId}`} query={query}
                emptyText={STATUSES.find(([v]) => v === status)[2]} />
      <PostComposerDialog open={asking} onClose={() => setAsking(false)} initialType="QUESTION"
                          initialCourseId={courseId} />
    </Stack>
  );
}
