import { useParams, useSearchParams } from 'react-router-dom';
import {
  Alert, Avatar, Badge, Box, Chip, CircularProgress, Paper, Stack, Tab, Tabs, Typography,
} from '@mui/material';
import { useGroup, useGroupPosts } from '../hooks/useGroups';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostList from '../components/post/PostList';
import GroupActions from '../components/group/GroupActions';
import GroupMembersTab from '../components/group/GroupMembersTab';
import GroupRequestsTab from '../components/group/GroupRequestsTab';
import GroupDocumentsTab from '../components/group/GroupDocumentsTab';
import { PRIVACY_LABEL } from '../utils/format';

export default function GroupPage() {
  const { id } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const { data: group, isLoading, isError } = useGroup(id);
  const posts = useGroupPosts(id, Boolean(group?.canViewContent));

  if (isLoading) return <Box sx={{ textAlign: 'center', mt: 6 }}><CircularProgress /></Box>;
  if (isError || !group) return <Alert severity="warning" sx={{ mt: 3 }}>Nhóm không tồn tại hoặc đã bị xóa.</Alert>;

  const isOwner = group.myRole === 'OWNER';
  const tabs = ['posts', 'members', 'documents', ...(isOwner ? ['requests'] : [])];
  const tab = tabs.includes(searchParams.get('tab')) ? searchParams.get('tab') : 'posts';

  return (
    <Box sx={{ maxWidth: 900, mx: 'auto', mt: 3 }}>
      <Paper sx={{ p: 3 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={3} sx={{ alignItems: { sm: 'center' } }}>
          <Avatar variant="rounded" src={group.avatarUrl ?? undefined} sx={{ width: 96, height: 96, fontSize: 40 }}>
            {group.name[0]}
          </Avatar>
          <Box sx={{ flexGrow: 1 }}>
            <Typography variant="h5">{group.name}</Typography>
            <Typography color="text.secondary">
              Nhóm {PRIVACY_LABEL[group.privacy].toLowerCase()} · {group.memberCount} thành viên
              {group.owner && ` · Quản trị: ${group.owner.fullName}`}
            </Typography>
            <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.5, mt: 1 }}>
              {group.course && <Chip size="small" variant="outlined" label={`${group.course.code} - ${group.course.name}`} />}
              {group.major && <Chip size="small" variant="outlined" label={group.major.name} />}
              {group.cohort && <Chip size="small" variant="outlined" label={`Khóa ${group.cohort}`} />}
            </Stack>
          </Box>
          <GroupActions group={group} />
        </Stack>
        {group.description && (
          <Typography sx={{ mt: 2, whiteSpace: 'pre-wrap' }}>{group.description}</Typography>
        )}
      </Paper>

      {!group.canViewContent ? (
        <Alert severity="info" sx={{ mt: 2 }}>
          Đây là nhóm riêng tư. Hãy tham gia để xem bài viết, thành viên và tài liệu của nhóm.
        </Alert>
      ) : (
        <>
          <Tabs value={tab} onChange={(_, v) => setSearchParams({ tab: v })} sx={{ mt: 2 }}>
            <Tab value="posts" label="Bài viết" />
            <Tab value="members" label="Thành viên" />
            <Tab value="documents" label="Tài liệu" />
            {isOwner && (
              <Tab value="requests" label={
                <Badge badgeContent={group.pendingCount} color="error" sx={{ pr: 1.5 }}>Yêu cầu</Badge>
              } />
            )}
          </Tabs>

          <Box sx={{ mt: 2 }}>
            {tab === 'posts' && (
              <Stack spacing={2}>
                {group.myStatus === 'JOINED' && <ComposerTrigger groupId={group.id} />}
                <PostList query={posts} hideGroup emptyText="Nhóm chưa có bài viết nào." />
              </Stack>
            )}
            {tab === 'members' && <Paper><GroupMembersTab group={group} /></Paper>}
            {tab === 'documents' && <Paper><GroupDocumentsTab group={group} /></Paper>}
            {tab === 'requests' && <Paper><GroupRequestsTab group={group} /></Paper>}
          </Box>
        </>
      )}
    </Box>
  );
}
