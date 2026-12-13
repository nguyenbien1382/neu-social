import { useState } from 'react';
import { Link as RouterLink, useSearchParams } from 'react-router-dom';
import {
  Alert, Autocomplete, Avatar, Badge, Box, Button, Grid, Link, Paper, Skeleton, Stack, Tab, Tabs, TextField, Typography,
} from '@mui/material';
import { MailOpen, Plus, School } from 'lucide-react';
import PageHeader from '../components/ui/PageHeader';
import { EmptyState, ErrorState } from '../components/ui/States';
import {
  useDiscoverGroups, useGroupAction, useMyGroupInvites, useMyGroups, useSuggestedGroups,
} from '../hooks/useGroups';
import { useDebounce } from '../hooks/useDebounce';
import { useCourses } from '../hooks/usePosts';
import { useMajors } from '../hooks/useProfile';
import { getErrorMessage } from '../utils/errors';
import GroupCard from '../components/group/GroupCard';
import GroupFormDialog from '../components/group/GroupFormDialog';

const TABS = ['discover', 'joined', 'pending', 'invites'];

export default function GroupsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const rawTab = searchParams.get('tab');
  const tab = TABS.includes(rawTab) ? rawTab : 'discover';
  const [creating, setCreating] = useState(false);
  const invites = useMyGroupInvites();
  const inviteCount = invites.data?.pages[0]?.totalElements ?? 0;

  return (
    <Box sx={{ maxWidth: 1000, mx: 'auto' }}>
      <PageHeader title="Nhóm học tập"
                  subtitle="Tìm nhóm theo học phần, chuyên ngành hoặc khóa để học cùng nhau."
                  action={(
                    <Button variant="contained" startIcon={<Plus size={18} />} onClick={() => setCreating(true)}>
                      Tạo nhóm
                    </Button>
                  )} />

      <Tabs value={tab} onChange={(_, v) => setSearchParams({ tab: v })} variant="scrollable"
            allowScrollButtonsMobile aria-label="Danh mục nhóm học tập"
            sx={{ mb: 2.5, borderBottom: 1, borderColor: 'divider' }}>
        <Tab value="discover" label="Khám phá" />
        <Tab value="joined" label="Nhóm của tôi" />
        <Tab value="pending" label="Đang chờ duyệt" />
        <Tab value="invites" label={inviteCount > 0
          ? <Badge color="error" badgeContent={inviteCount} sx={{ pr: 1.75 }}>Lời mời</Badge>
          : 'Lời mời'} />
      </Tabs>

      {tab === 'discover' && <DiscoverTab />}
      {tab === 'joined' && <MyGroupsTab status="JOINED" empty="Bạn chưa tham gia nhóm nào." />}
      {tab === 'pending' && <MyGroupsTab status="PENDING" empty="Không có yêu cầu nào đang chờ duyệt." />}
      {tab === 'invites' && <InvitesTab query={invites} />}

      <GroupFormDialog open={creating} onClose={() => setCreating(false)} />
    </Box>
  );
}

function DiscoverTab() {
  const { data: courses = [] } = useCourses();
  const { data: majors = [] } = useMajors();
  const [text, setText] = useState('');
  const [courseId, setCourseId] = useState(null);
  const [majorId, setMajorId] = useState(null);
  const [cohort, setCohort] = useState('');
  const q = useDebounce(text.trim(), 300);
  const debouncedCohort = useDebounce(cohort.trim(), 300);
  const cohortNum = Number(debouncedCohort);
  const cohortValid = debouncedCohort === '' || (Number.isInteger(cohortNum) && cohortNum >= 1 && cohortNum <= 99);

  const filters = {
    q: q || undefined,
    courseId: courseId ?? undefined,
    majorId: majorId ?? undefined,
    cohort: debouncedCohort && cohortValid ? cohortNum : undefined,
  };
  const query = useDiscoverGroups(filters);
  const noFilter = !q && !courseId && !majorId && !filters.cohort;

  return (
    <>
      {noFilter && <SuggestedGroups />}
      <Paper sx={{ p: 2, mb: 2.5 }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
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
                   error={!cohortValid} helperText={!cohortValid ? 'Từ 1 đến 99' : undefined}
                   slotProps={{ htmlInput: { min: 1, max: 99 } }}
                   value={cohort} onChange={(e) => setCohort(e.target.value)} />
      </Stack>
      </Paper>
      <GroupGrid query={query} empty="Không tìm thấy nhóm phù hợp." />
    </>
  );
}

/** A short row of groups the backend thinks fit you (same course, major, friends inside...) */
function SuggestedGroups() {
  const { data = [] } = useSuggestedGroups(3);
  if (data.length === 0) return null;
  return (
    <Box sx={{ mb: 3 }}>
      <Typography variant="subtitle1" component="h2" sx={{ mb: 1.25 }}>Gợi ý cho bạn</Typography>
      <Grid container spacing={2}>
        {data.map((g) => <Grid key={g.id} size={{ xs: 12, sm: 6, md: 4 }}><GroupCard group={g} /></Grid>)}
      </Grid>
      <Typography variant="subtitle1" component="h2" sx={{ mt: 3 }}>Tất cả nhóm</Typography>
    </Box>
  );
}

function InviteRow({ group, invitedAt }) {
  const action = useGroupAction(group.id);
  return (
    <Paper sx={{ p: 1.5 }}>
      <Box sx={{ display: 'flex', alignItems: 'center', flexWrap: 'wrap', gap: 1.5 }}>
        <Avatar variant="rounded" src={group.avatarUrl ?? undefined} sx={{ width: 48, height: 48, borderRadius: 3 }}>
          {group.name?.[0]}
        </Avatar>
        <Box sx={{ flex: '1 1 200px', minWidth: 0 }}>
          <Link component={RouterLink} to={`/groups/${group.id}`} underline="hover"
                sx={{ fontWeight: 600, color: 'secondary.main' }}>
            {group.name}
          </Link>
          <Typography variant="body2" color="text.secondary">
            {group.invitedBy ? `${group.invitedBy.fullName} đã mời bạn` : 'Bạn được mời tham gia'}
            {invitedAt && ` · ${new Date(invitedAt).toLocaleDateString('vi-VN')}`} · {group.memberCount} thành viên
          </Typography>
        </Box>
        <Stack direction="row" spacing={1} sx={{ ml: 'auto' }}>
          <Button size="small" variant="contained" disabled={action.isPending}
                  onClick={() => action.mutate({ action: 'acceptInvite' })}>
            Tham gia
          </Button>
          <Button size="small" variant="outlined" disabled={action.isPending}
                  onClick={() => action.mutate({ action: 'declineInvite' })}>
            Từ chối
          </Button>
        </Stack>
      </Box>
      {action.isError && <Alert severity="error" sx={{ mt: 1 }}>{getErrorMessage(action.error)}</Alert>}
    </Paper>
  );
}

function InvitesTab({ query }) {
  if (query.isLoading) return <Skeleton variant="rounded" height={80} />;
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;
  const items = query.data.pages.flatMap((p) => p.items);
  if (items.length === 0) {
    return <Paper><EmptyState icon={MailOpen} title="Không có lời mời nào"
                              description="Khi bạn bè mời bạn vào một nhóm, lời mời sẽ xuất hiện ở đây." /></Paper>;
  }
  return (
    <Stack spacing={1.5}>
      {items.map(({ group, invitedAt }) => <InviteRow key={group.id} group={group} invitedAt={invitedAt} />)}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center' }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>Xem thêm</Button>
        </Box>
      )}
    </Stack>
  );
}

function MyGroupsTab({ status, empty }) {
  const query = useMyGroups(status);
  return <GroupGrid query={query} empty={empty} />;
}

function GroupGrid({ query, empty }) {
  if (query.isLoading) {
    return (
      <Grid container spacing={2} role="status" aria-label="Đang tải nhóm">
        {[0, 1, 2].map((i) => (
          <Grid key={i} size={{ xs: 12, sm: 6, md: 4 }}><Skeleton variant="rounded" height={176} sx={{ borderRadius: 4 }} /></Grid>
        ))}
      </Grid>
    );
  }
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;

  const groups = query.data.pages.flatMap((p) => p.items);
  if (groups.length === 0) return <Paper><EmptyState icon={School} title={empty} /></Paper>;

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
        <Box sx={{ textAlign: 'center', mt: 2.5 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
