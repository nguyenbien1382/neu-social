import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Alert, Autocomplete, Box, Button, CircularProgress, Grid, Stack, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import { useDiscoverGroups, useMyGroups } from '../hooks/useGroups';
import { useCourses } from '../hooks/usePosts';
import { useMajors } from '../hooks/useProfile';
import { getErrorMessage } from '../utils/errors';
import GroupCard from '../components/group/GroupCard';
import GroupFormDialog from '../components/group/GroupFormDialog';

export default function GroupsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const tab = searchParams.get('tab') ?? 'discover';
  const [creating, setCreating] = useState(false);

  return (
    <Box sx={{ maxWidth: 1000, mx: 'auto', mt: 3 }}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
        <Typography variant="h5">Nhóm học tập</Typography>
        <Button variant="contained" onClick={() => setCreating(true)}>Tạo nhóm</Button>
      </Stack>

      <Tabs value={tab} onChange={(_, v) => setSearchParams({ tab: v })} sx={{ mb: 2 }}>
        <Tab value="discover" label="Khám phá" />
        <Tab value="joined" label="Nhóm của tôi" />
        <Tab value="pending" label="Đang chờ duyệt" />
      </Tabs>

      {tab === 'discover' && <DiscoverTab />}
      {tab === 'joined' && <MyGroupsTab status="JOINED" empty="Bạn chưa tham gia nhóm nào." />}
      {tab === 'pending' && <MyGroupsTab status="PENDING" empty="Không có yêu cầu nào đang chờ duyệt." />}

      <GroupFormDialog open={creating} onClose={() => setCreating(false)} />
    </Box>
  );
}

function DiscoverTab() {
  const { data: courses = [] } = useCourses();
  const { data: majors = [] } = useMajors();
  const [text, setText] = useState('');
  const [q, setQ] = useState('');
  const [courseId, setCourseId] = useState(null);
  const [majorId, setMajorId] = useState(null);
  const [cohort, setCohort] = useState('');

  // Wait 300 ms after typing before searching
  useEffect(() => {
    const t = setTimeout(() => setQ(text.trim()), 300);
    return () => clearTimeout(t);
  }, [text]);

  const filters = {
    q: q || undefined,
    courseId: courseId ?? undefined,
    majorId: majorId ?? undefined,
    cohort: cohort || undefined,
  };
  const query = useDiscoverGroups(filters);

  return (
    <>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <TextField fullWidth size="small" label="Tìm theo tên nhóm" value={text}
                   onChange={(e) => setText(e.target.value)} />
        <Autocomplete fullWidth size="small" options={courses} getOptionLabel={(c) => `${c.code} - ${c.name}`}
                      value={courses.find((c) => c.id === courseId) ?? null}
                      onChange={(_, c) => setCourseId(c?.id ?? null)}
                      renderInput={(params) => <TextField {...params} label="Học phần" />} />
        <Autocomplete fullWidth size="small" options={majors} getOptionLabel={(m) => m.name}
                      value={majors.find((m) => m.id === majorId) ?? null}
                      onChange={(_, m) => setMajorId(m?.id ?? null)}
                      renderInput={(params) => <TextField {...params} label="Chuyên ngành" />} />
        <TextField size="small" label="Khóa" type="number" sx={{ minWidth: 100 }}
                   value={cohort} onChange={(e) => setCohort(e.target.value)} />
      </Stack>
      <GroupGrid query={query} empty="Không tìm thấy nhóm phù hợp." />
    </>
  );
}

function MyGroupsTab({ status, empty }) {
  const query = useMyGroups(status);
  return <GroupGrid query={query} empty={empty} />;
}

function GroupGrid({ query, empty }) {
  if (query.isLoading) return <Box sx={{ textAlign: 'center', py: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error">{getErrorMessage(query.error)}</Alert>;

  const groups = query.data.pages.flatMap((p) => p.items);
  if (groups.length === 0) return <Typography color="text.secondary" sx={{ py: 3 }}>{empty}</Typography>;

  return (
    <>
      <Grid container spacing={2}>
        {groups.map((g) => (
          <Grid key={g.id} size={{ xs: 12, sm: 6, md: 4 }}>
            <GroupCard group={g} />
          </Grid>
        ))}
      </Grid>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2 }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
