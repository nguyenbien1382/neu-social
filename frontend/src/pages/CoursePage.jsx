import { useState } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';
import {
  Box, Button, Chip, Grid, Paper, Stack, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import { Building2, FileText, FolderOpen, School, SearchX, SquarePen, Users } from 'lucide-react';
import { useCourse, useCourseDocuments, useCoursePosts } from '../hooks/useCourse';
import { useDiscoverGroups } from '../hooks/useGroups';
import { useDebounce } from '../hooks/useDebounce';
import CourseFollowButton from '../components/course/CourseFollowButton';
import PostList from '../components/post/PostList';
import PostComposerDialog from '../components/post/PostComposerDialog';
import QuestionsBoard from '../components/post/QuestionsBoard';
import GroupCard from '../components/group/GroupCard';
import { DocumentResult, ResultList } from '../components/search/SearchResults';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/States';
import PageTitle from '../components/ui/PageTitle';

const TABS = [['posts', 'Bài viết'], ['questions', 'Hỏi đáp'], ['documents', 'Tài liệu'], ['groups', 'Nhóm học tập']];

function Stat({ icon: Icon, value, label }) {
  return (
    <Typography variant="body2" color="text.secondary" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
      <Icon size={15} />
      <Box component="span" sx={{ fontWeight: 700, color: 'secondary.main' }}>{value}</Box> {label}
    </Typography>
  );
}

export default function CoursePage() {
  const { id } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const { data: course, isLoading, isError, error, refetch } = useCourse(id);
  const tab = TABS.some(([k]) => k === searchParams.get('tab')) ? searchParams.get('tab') : 'posts';

  if (isLoading) return <LoadingState />;
  if (isError || !course) {
    const notFound = !error || error?.response?.status === 404;
    return (
      <Paper sx={{ maxWidth: 900, mx: 'auto' }}>
        <PageTitle>{notFound ? 'Không tìm thấy học phần' : 'Lỗi tải học phần'}</PageTitle>
        {notFound
          ? <EmptyState icon={SearchX} title="Không tìm thấy học phần" description="Học phần không tồn tại hoặc đã bị xóa." />
          : <ErrorState error={error} onRetry={refetch} />}
      </Paper>
    );
  }

  return (
    <Box sx={{ maxWidth: 900, mx: 'auto' }}>
      <PageTitle>{`${course.code} - ${course.name}`}</PageTitle>
      <Paper sx={{ overflow: 'hidden' }}>
        <Box aria-hidden sx={{ height: { xs: 64, sm: 84 }, background: (t) => t.gradients.group }} />
        <Box sx={{ px: { xs: 2, sm: 3 }, pb: 2.5, pt: 2 }}>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'flex-start' } }}>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 0.5 }}>
                <Chip size="small" color="primary" label={course.code} sx={{ fontWeight: 700 }} />
                {course.credits != null && (
                  <Typography variant="body2" color="text.secondary">{course.credits} tín chỉ</Typography>
                )}
              </Stack>
              <Typography variant="h5" component="h1" sx={{ overflowWrap: 'anywhere' }}>{course.name}</Typography>
              {course.faculty && (
                <Typography variant="body2" color="text.secondary"
                            sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5, mt: 0.5 }}>
                  <Building2 size={15} /> {course.faculty.name}
                </Typography>
              )}
              <Stack direction="row" spacing={2} useFlexGap sx={{ flexWrap: 'wrap', mt: 1.25 }}>
                <Stat icon={Users} value={course.followerCount} label="người theo dõi" />
                <Stat icon={FileText} value={course.postCount} label="bài viết" />
                <Stat icon={School} value={course.groupCount} label="nhóm" />
              </Stack>
            </Box>
            <Box sx={{ flexShrink: 0 }}><CourseFollowButton course={course} /></Box>
          </Stack>
        </Box>
        <Tabs value={tab} onChange={(_, v) => setSearchParams(v === 'posts' ? {} : { tab: v })} variant="scrollable"
              allowScrollButtonsMobile aria-label="Nội dung học phần"
              sx={{ px: { xs: 0.5, sm: 1.5 }, borderTop: 1, borderColor: 'divider' }}>
          {TABS.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
        </Tabs>
      </Paper>

      <Box sx={{ mt: 2, maxWidth: tab === 'groups' ? 'none' : 680, mx: 'auto' }}>
        {tab === 'posts' && <PostsTab key={course.id} course={course} />}
        {tab === 'questions' && <QuestionsBoard key={course.id} courseId={course.id} />}
        {tab === 'documents' && <DocumentsTab key={course.id} course={course} />}
        {tab === 'groups' && <GroupsTab key={course.id} course={course} />}
      </Box>
    </Box>
  );
}

function PostsTab({ course }) {
  const posts = useCoursePosts(course.id);
  const [writing, setWriting] = useState(false);
  return (
    <Stack spacing={2}>
      <Button variant="contained" startIcon={<SquarePen size={17} />} onClick={() => setWriting(true)}
              sx={{ alignSelf: 'flex-start' }}>
        Viết bài về {course.code}
      </Button>
      <PostList query={posts} emptyText="Chưa có bài viết nào gắn học phần này." />
      <PostComposerDialog open={writing} onClose={() => setWriting(false)} initialCourseId={course.id} />
    </Stack>
  );
}

function DocumentsTab({ course }) {
  const [text, setText] = useState('');
  const q = useDebounce(text.trim(), 300);
  const query = useCourseDocuments(course.id, q);
  const empty = query.data && query.data.pages[0].items.length === 0;

  return (
    <Stack spacing={2}>
      <TextField size="small" label="Tìm tài liệu theo tên" value={text} onChange={(e) => setText(e.target.value)} />
      {empty && !q ? (
        <Paper>
          <EmptyState icon={FolderOpen} title="Chưa có tài liệu nào"
                      description="Tài liệu đính kèm trong các bài viết của học phần sẽ được gom lại ở đây." />
        </Paper>
      ) : (
        <ResultList query={query}
                    render={(item) => <DocumentResult key={`${item.fileId}-${item.postId}`} item={item} />} />
      )}
    </Stack>
  );
}

function GroupsTab({ course }) {
  const query = useDiscoverGroups({ courseId: course.id });
  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;
  const groups = query.data.pages.flatMap((p) => p.items);
  if (groups.length === 0) {
    return (
      <Paper>
        <EmptyState icon={School} title="Chưa có nhóm học tập nào cho học phần này"
                    description="Bạn có thể tạo nhóm mới ở trang Nhóm học tập và chọn học phần này." />
      </Paper>
    );
  }
  return (
    <>
      <Grid container spacing={2}>
        {groups.map((g) => <Grid key={g.id} size={{ xs: 12, sm: 6, md: 4 }}><GroupCard group={g} /></Grid>)}
      </Grid>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2.5 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>Xem thêm</Button>
        </Box>
      )}
    </>
  );
}
