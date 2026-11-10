import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Alert, Box, Button, CircularProgress, MenuItem, Stack, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import {
  MIN_LENGTH, useSearchAll, useSearchDocuments, useSearchGroups, useSearchPosts, useSearchUsers,
} from '../hooks/useSearch';
import { useMajors } from '../hooks/useProfile';
import { useCourses, useTags } from '../hooks/usePosts';
import { getErrorMessage } from '../utils/errors';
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

function CohortFilter({ value, onChange }) {
  return (
    <TextField size="small" label="Khóa" type="number" value={value} sx={{ width: 110 }}
               onChange={(e) => onChange(e.target.value)} />
  );
}

export default function SearchPage() {
  const [params, setParams] = useSearchParams();
  const q = (params.get('q') ?? '').trim();
  const tab = TABS.some(([value]) => value === params.get('tab')) ? params.get('tab') : 'all';
  const setTab = (value) => setParams({ q, tab: value });

  if (q.length < MIN_LENGTH) {
    return <Alert severity="info" sx={{ mt: 3 }}>Nhập ít nhất {MIN_LENGTH} ký tự để tìm kiếm.</Alert>;
  }

  return (
    <Box sx={{ maxWidth: 800, mx: 'auto', mt: 3 }}>
      <Typography variant="h6">Kết quả tìm kiếm cho "{q}"</Typography>
      <Tabs value={tab} onChange={(_, value) => setTab(value)} sx={{ mb: 2 }} variant="scrollable">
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
        <Typography variant="subtitle1" sx={{ fontWeight: 700 }}>{title} ({page.totalElements})</Typography>
        {page.hasNext && <Button size="small" onClick={() => onMore(tab)}>Xem tất cả</Button>}
      </Stack>
      <Stack spacing={1.5}>{page.items.map(render)}</Stack>
    </Box>
  );
}

function AllTab({ q, onMore }) {
  const { data, isLoading, isError, error } = useSearchAll(q);

  if (isLoading) return <Box sx={{ textAlign: 'center', mt: 4 }}><CircularProgress /></Box>;
  if (isError) return <Alert severity="error">{getErrorMessage(error)}</Alert>;

  const empty = [data.users, data.posts, data.documents, data.groups].every((p) => p.items.length === 0);
  if (empty) return <Alert severity="info">Không tìm thấy kết quả</Alert>;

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
  const query = useSearchUsers(q, clean({ majorId, cohort }));

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={FILTER_ROW}>
        <SelectFilter label="Ngành" value={majorId} onChange={setMajorId}
                      options={majors.map((m) => ({ value: m.id, label: m.name }))} />
        <CohortFilter value={cohort} onChange={setCohort} />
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
  const query = useSearchGroups(q, clean({ courseId, majorId, cohort }));

  return (
    <>
      <Stack direction="row" spacing={1.5} useFlexGap sx={FILTER_ROW}>
        <SelectFilter label="Học phần" value={courseId} onChange={setCourseId}
                      options={courses.map((c) => ({ value: c.id, label: `${c.code} - ${c.name}` }))} />
        <SelectFilter label="Ngành" value={majorId} onChange={setMajorId}
                      options={majors.map((m) => ({ value: m.id, label: m.name }))} />
        <CohortFilter value={cohort} onChange={setCohort} />
      </Stack>
      <ResultList query={query} render={(group) => <GroupCard key={group.id} group={group} />} />
    </>
  );
}
