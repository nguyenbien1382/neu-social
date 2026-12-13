import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Box, Button, MenuItem, Paper, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import { Search, SearchX } from 'lucide-react';
import PageHeader from '../components/ui/PageHeader';
import PageTitle from '../components/ui/PageTitle';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/States';
import {
  MIN_LENGTH, useSearchAll, useSearchDocuments, useSearchGroups, useSearchPosts, useSearchUsers,
} from '../hooks/useSearch';
import { useDebounce } from '../hooks/useDebounce';
import { useMajors } from '../hooks/useProfile';
import { useCourses, useTags } from '../hooks/usePosts';
import PostCard from '../components/post/PostCard';
import GroupCard from '../components/group/GroupCard';
import { DocumentResult, ResultList, UserResult } from '../components/search/SearchResults';

const TABS = [
  ['all', 'Tất cả'], ['users', 'Người dùng'], ['posts', 'Bài viết'],
  ['documents', 'Tài liệu'], ['groups', 'Nhóm'],
];

const TIME_OPTIONS = [
  { value: 1, label: '24 giờ qua' }, { value: 7, label: '7 ngày qua' },
  { value: 30, label: '30 ngày qua' }, { value: 365, label: '1 năm qua' },
];

const FILTER_ROW = { mb: 2, flexWrap: 'wrap' };

/** Drops empty filters, so the query key and the request only contain real values. */
const clean = (filters) =>
  Object.fromEntries(Object.entries(filters).filter(([, v]) => v !== '' && v != null));

function SelectFilter({ label, value, onChange, options }) {
  return (
    <TextField select size="small" label={label} value={value} sx={{ minWidth: 180 }}
               onChange={(e) => onChange(e.target.value)}>
      <MenuItem value="">Tất cả</MenuItem>
      {options.map((o) => <MenuItem key={o.value} value={o.value}>{o.label}</MenuItem>)}
    </TextField>
  );
}

const parseCohort = (raw) => {
  const trimmed = raw.trim();
  if (!trimmed) return { valid: true, value: '' };
  const n = Number(trimmed);
  return Number.isInteger(n) && n >= 1 && n <= 99 ? { valid: true, value: n } : { valid: false, value: '' };
};

function CohortFilter({ value, onChange, invalid = false }) {
  return (
    <TextField size="small" label="Khóa" type="number" value={value} sx={{ width: 110 }}
               error={invalid} helperText={invalid ? 'Từ 1 đến 99' : undefined}
               slotProps={{ htmlInput: { min: 1, max: 99 } }}
               onChange={(e) => onChange(e.target.value)} />
  );
}

export default function SearchPage() {
  const [params, setParams] = useSearchParams();
  const q = (params.get('q') ?? '').trim();
  const tab = TABS.some(([value]) => value === params.get('tab')) ? params.get('tab') : 'all';
  const setTab = (value) => setParams({ q, tab: value });

  if (q.length < MIN_LENGTH) {
    return (
      <Paper sx={{ maxWidth: 800, mx: 'auto' }}>
        <PageTitle>Tìm kiếm</PageTitle>
        <EmptyState icon={Search} title="Bạn muốn tìm gì?"
                    description={`Nhập ít nhất ${MIN_LENGTH} ký tự vào ô tìm kiếm phía trên để tìm bạn bè, nhóm, bài viết và tài liệu.`} />
      </Paper>
    );
  }

  return (
    <Box sx={{ maxWidth: 800, mx: 'auto' }}>
      <PageHeader title={<>Kết quả cho “{q}”</>} documentTitle={`Tìm kiếm: ${q}`} sx={{ mb: 1 }} />
      <Tabs value={tab} onChange={(_, value) => setTab(value)} variant="scrollable" allowScrollButtonsMobile
            aria-label="Loại kết quả tìm kiếm"
            sx={{ mb: 2.5, borderBottom: 1, borderColor: 'divider' }}>
        {TABS.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
      </Tabs>

      {/* key={q} resets the filters when the keyword changes */}
      {tab === 'all' && <AllTab q={q} onMore={setTab} />}
      {tab === 'users' && <UsersTab key={q} q={q} />}
      {tab === 'posts' && <PostsTab key={q} q={q} />}
      {tab === 'documents' && <DocumentsTab key={q} q={q} />}
      {tab === 'groups' && <GroupsTab key={q} q={q} />}
    </Box>
  );
}

// ---------- "Tất cả": the first results of each type (UC07) ----------

function Section({ title, page, tab, onMore, render }) {
  if (page.items.length === 0) return null;
  return (
    <Box sx={{ mb: 3 }}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
        <Typography variant="subtitle1" component="h2">
          {title} <Box component="span" sx={{ color: 'text.secondary', fontWeight: 500 }}>· {page.totalElements}</Box>
        </Typography>
        {page.hasNext && <Button size="small" onClick={() => onMore(tab)}>Xem tất cả</Button>}
      </Stack>
      <Stack spacing={1.5}>{page.items.map(render)}</Stack>
    </Box>
  );
}

function AllTab({ q, onMore }) {
  const { data, isLoading, isError, error, refetch } = useSearchAll(q);

  if (isLoading) return <LoadingState label="Đang tìm kiếm..." />;
  if (isError) return <Paper><ErrorState error={error} onRetry={refetch} /></Paper>;

  const empty = [data.users, data.posts, data.documents, data.groups].every((p) => p.items.length === 0);
  if (empty) {
    return (
      <Paper>
        <EmptyState icon={SearchX} title="Không tìm thấy kết quả"
                    description="Hãy thử từ khóa khác hoặc kiểm tra lại chính tả." />
      </Paper>
    );
  }

  return (
    <>
      <Section title="Người dùng" page={data.users} tab="users" onMore={onMore}
               render={(item) => <UserResult key={item.user.id} item={item} />} />
      <Section title="Nhóm" page={data.groups} tab="groups" onMore={onMore}
               render={(group) => <GroupCard key={group.id} group={group} />} />
      <Section title="Bài viết" page={data.posts} tab="posts" onMore={onMore}
               render={(post) => <PostCard key={post.id} post={post} />} />
      <Section title="Tài liệu" page={data.documents} tab="documents" onMore={onMore}
               render={(item) => <DocumentResult key={`${item.fileId}-${item.postId}`} item={item} />} />
    </>
  );
}

// ---------- one tab per type, each with its own filters ----------

function UsersTab({ q }) {
  const { data: majors = [] } = useMajors();
  const [majorId, setMajorId] = useState('');
  const [cohort, setCohort] = useState('');
  const debouncedCohort = useDebounce(cohort, 300);
  const parsedCohort = parseCohort(debouncedCohort);
  const query = useSearchUsers(q, clean({ majorId, cohort: parsedCohort.value }));

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={FILTER_ROW}>
        <SelectFilter label="Ngành" value={majorId} onChange={setMajorId}
                      options={majors.map((m) => ({ value: m.id, label: m.name }))} />
        <CohortFilter value={cohort} onChange={setCohort} invalid={!parsedCohort.valid} />
      </Stack>
      <ResultList query={query} render={(item) => <UserResult key={item.user.id} item={item} />} />
    </>
  );
}

function PostsTab({ q }) {
  const { data: courses = [] } = useCourses();
  const { data: tags = [] } = useTags();
  const [courseId, setCourseId] = useState('');
  const [tagId, setTagId] = useState('');
  const [days, setDays] = useState('');
  const query = useSearchPosts(q, clean({ courseId, tagId, days }));

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={FILTER_ROW}>
        <SelectFilter label="Học phần" value={courseId} onChange={setCourseId}
                      options={courses.map((c) => ({ value: c.id, label: `${c.code} - ${c.name}` }))} />
        <SelectFilter label="Thẻ" value={tagId} onChange={setTagId}
                      options={tags.map((t) => ({ value: t.id, label: t.name }))} />
        <SelectFilter label="Thời gian" value={days} onChange={setDays} options={TIME_OPTIONS} />
      </Stack>
      <ResultList query={query} render={(post) => <PostCard key={post.id} post={post} />} />
    </>
  );
}

function DocumentsTab({ q }) {
  const { data: courses = [] } = useCourses();
  const [courseId, setCourseId] = useState('');
  const [days, setDays] = useState('');
  const query = useSearchDocuments(q, clean({ courseId, days }));

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={FILTER_ROW}>
        <SelectFilter label="Học phần" value={courseId} onChange={setCourseId}
                      options={courses.map((c) => ({ value: c.id, label: `${c.code} - ${c.name}` }))} />
        <SelectFilter label="Thời gian" value={days} onChange={setDays} options={TIME_OPTIONS} />
      </Stack>
      <ResultList query={query}
                  render={(item) => <DocumentResult key={`${item.fileId}-${item.postId}`} item={item} />} />
    </>
  );
}

function GroupsTab({ q }) {
  const { data: courses = [] } = useCourses();
  const { data: majors = [] } = useMajors();
  const [courseId, setCourseId] = useState('');
  const [majorId, setMajorId] = useState('');
  const [cohort, setCohort] = useState('');
  const debouncedCohort = useDebounce(cohort, 300);
  const parsedCohort = parseCohort(debouncedCohort);
  const query = useSearchGroups(q, clean({ courseId, majorId, cohort: parsedCohort.value }));

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={FILTER_ROW}>
        <SelectFilter label="Học phần" value={courseId} onChange={setCourseId}
                      options={courses.map((c) => ({ value: c.id, label: `${c.code} - ${c.name}` }))} />
        <SelectFilter label="Ngành" value={majorId} onChange={setMajorId}
                      options={majors.map((m) => ({ value: m.id, label: m.name }))} />
        <CohortFilter value={cohort} onChange={setCohort} invalid={!parsedCohort.valid} />
      </Stack>
      <ResultList query={query} render={(group) => <GroupCard key={group.id} group={group} />} />
    </>
  );
}
