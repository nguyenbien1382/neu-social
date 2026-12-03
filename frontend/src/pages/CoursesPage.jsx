import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Box, Button, Grid, MenuItem, Paper, Skeleton, Stack, Tab, Tabs, TextField } from '@mui/material';
import { BookOpen } from 'lucide-react';
import { useCourseList } from '../hooks/useCourse';
import { useFaculties } from '../hooks/useProfile';
import { useDebounce } from '../hooks/useDebounce';
import PageHeader from '../components/ui/PageHeader';
import { EmptyState, ErrorState } from '../components/ui/States';
import CourseCard from '../components/course/CourseCard';

export default function CoursesPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const followed = searchParams.get('tab') === 'followed';
  const { data: faculties = [] } = useFaculties();
  const [text, setText] = useState('');
  const [facultyId, setFacultyId] = useState('');
  const q = useDebounce(text.trim(), 300);

  const params = { ...(q && { q }), ...(facultyId !== '' && { facultyId }), ...(followed && { followed: true }) };
  const query = useCourseList(params);
  const hasFilter = Boolean(q || facultyId !== '');

  return (
    <Box sx={{ maxWidth: 1000, mx: 'auto' }}>
      <PageHeader title="Học phần"
                  subtitle="Theo dõi học phần để thấy bài viết, câu hỏi và tài liệu của học phần đó trên bảng tin." />
      <Tabs value={followed ? 'followed' : 'all'} onChange={(_, v) => setSearchParams(v === 'all' ? {} : { tab: v })}
            aria-label="Danh mục học phần"
            sx={{ mb: 2.5, borderBottom: 1, borderColor: 'divider' }}>
        <Tab value="all" label="Tất cả học phần" />
        <Tab value="followed" label="Đang theo dõi" />
      </Tabs>

      <Paper sx={{ p: 2, mb: 2.5 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField fullWidth size="small" label="Tìm theo mã hoặc tên học phần" value={text}
                     onChange={(e) => setText(e.target.value)} />
          <TextField select size="small" label="Khoa/Viện" value={facultyId} sx={{ minWidth: 240 }}
                     onChange={(e) => setFacultyId(e.target.value)}>
            <MenuItem value="">Tất cả khoa</MenuItem>
            {faculties.map((f) => <MenuItem key={f.id} value={f.id}>{f.name}</MenuItem>)}
          </TextField>
        </Stack>
      </Paper>

      <CourseGrid query={query}
                  empty={followed && !hasFilter ? 'Bạn chưa theo dõi học phần nào' : 'Không tìm thấy học phần phù hợp'}
                  hint={followed && !hasFilter ? 'Mở tab “Tất cả học phần” và nhấn “Theo dõi” trên học phần bạn đang học.' : undefined} />
    </Box>
  );
}

function CourseGrid({ query, empty, hint }) {
  if (query.isLoading) {
    return (
      <Grid container spacing={2} role="status" aria-label="Đang tải học phần">
        {[0, 1, 2].map((i) => (
          <Grid key={i} size={{ xs: 12, sm: 6, md: 4 }}><Skeleton variant="rounded" height={190} sx={{ borderRadius: 4 }} /></Grid>
        ))}
      </Grid>
    );
  }
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;

  const courses = query.data.pages.flatMap((p) => p.items);
  if (courses.length === 0) return <Paper><EmptyState icon={BookOpen} title={empty} description={hint} /></Paper>;

  return (
    <>
      <Grid container spacing={2}>
        {courses.map((c) => (
          <Grid key={c.id} size={{ xs: 12, sm: 6, md: 4 }}><CourseCard course={c} /></Grid>
        ))}
      </Grid>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2.5 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
