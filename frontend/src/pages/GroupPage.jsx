import { Link as RouterLink, useParams, useSearchParams } from 'react-router-dom';
import { Alert, Avatar, Badge, Box, Chip, Paper, Stack, Tab, Tabs, Typography } from '@mui/material';
import { BookOpen, CalendarDays, Globe, GraduationCap, Lock, SearchX, Users } from 'lucide-react';
import { useGroup, useGroupPinned, useGroupPosts } from '../hooks/useGroups';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostCard from '../components/post/PostCard';
import PostList from '../components/post/PostList';
import GroupActions from '../components/group/GroupActions';
import GroupMembersTab from '../components/group/GroupMembersTab';
import GroupRequestsTab from '../components/group/GroupRequestsTab';
import GroupDocumentsTab from '../components/group/GroupDocumentsTab';
import GroupDeadlinesTab from '../components/group/GroupDeadlinesTab';
import GroupBansTab from '../components/group/GroupBansTab';
import { EmptyState, LoadingState } from '../components/ui/States';
import PageTitle from '../components/ui/PageTitle';
import { PRIVACY_LABEL } from '../utils/format';

export default function GroupPage() {
  const { id } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const { data: group, isLoading, isError } = useGroup(id);
  const posts = useGroupPosts(id, Boolean(group?.canViewContent));
  const { data: pinned = [] } = useGroupPinned(id, Boolean(group?.canViewContent));

  if (isLoading) return <LoadingState />;
  if (isError || !group) {
    return (
      <Paper sx={{ maxWidth: 900, mx: 'auto' }}>
        <EmptyState icon={SearchX} title="Không tìm thấy nhóm" description="Nhóm không tồn tại hoặc đã bị xóa." />
      </Paper>
    );
  }

  // Owner and moderators handle join requests and bans
  const canModerate = Boolean(group.canModerate);
  const tabs = ['posts', 'members', 'documents', 'deadlines', ...(canModerate ? ['requests', 'bans'] : [])];
  const tab = tabs.includes(searchParams.get('tab')) ? searchParams.get('tab') : 'posts';
  const PrivacyIcon = group.privacy === 'PUBLIC' ? Globe : Lock;
  const pinnedIds = new Set(pinned.map((p) => p.id));

  return (
    <Box sx={{ maxWidth: 900, mx: 'auto' }}>
      <PageTitle>{group.name}</PageTitle>
      <Paper sx={{ overflow: 'hidden' }}>
        {/* Cover: sage, so a group never looks like a person's profile (navy) */}
        <Box aria-hidden sx={{ height: { xs: 84, sm: 112 }, position: 'relative', overflow: 'hidden',
                               background: (t) => t.gradients.group }}>
          <Box sx={{ position: 'absolute', width: 200, height: 200, borderRadius: '50%', right: -50, top: -110,
                     bgcolor: 'primary.main', opacity: 0.16 }} />
          <Box sx={{ position: 'absolute', width: 120, height: 120, borderRadius: '50%', right: 120, bottom: -80,
                     bgcolor: 'secondary.main', opacity: 0.08 }} />
        </Box>

        <Box sx={{ px: { xs: 2, sm: 3 }, pb: 3 }}>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={{ xs: 1.5, sm: 2.5 }}
                 sx={{ alignItems: { xs: 'flex-start', sm: 'flex-end' }, mt: '-44px' }}>
            <Avatar variant="rounded" src={group.avatarUrl ?? undefined}
                    sx={{ width: 96, height: 96, fontSize: 38, borderRadius: 4, border: 4,
                          borderColor: 'background.paper', boxShadow: 1, flexShrink: 0 }}>
              {group.name[0]}
            </Avatar>
            <Box sx={{ flexGrow: 1, minWidth: 0 }}>
              <Typography variant="h5" component="h1" sx={{ overflowWrap: 'anywhere' }}>{group.name}</Typography>
              <Stack direction="row" spacing={1.5} useFlexGap
                     sx={{ flexWrap: 'wrap', alignItems: 'center', mt: 0.5, color: 'text.secondary' }}>
                <Typography variant="body2" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
                  <PrivacyIcon size={15} /> Nhóm {PRIVACY_LABEL[group.privacy].toLowerCase()}
                </Typography>
                <Typography variant="body2" sx={{ display: 'inline-flex', alignItems: 'center', gap: 0.5 }}>
                  <Users size={15} /> {group.memberCount} thành viên
                </Typography>
                {group.owner && <Typography variant="body2">Quản trị: {group.owner.fullName}</Typography>}
              </Stack>
            </Box>
            <Box sx={{ flexShrink: 0, width: { xs: '100%', sm: 'auto' } }}>
              <GroupActions group={group} />
            </Box>
          </Stack>

          {(group.course || group.major || group.cohort) && (
            <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 1, mt: 2 }}>
              {group.course && (
                <Chip size="small" icon={<BookOpen size={14} />} label={`${group.course.code} - ${group.course.name}`}
                      clickable component={RouterLink} to={`/courses/${group.course.id}`} sx={{ maxWidth: '100%' }} />
              )}
              {group.major && <Chip size="small" icon={<GraduationCap size={14} />} label={group.major.name} sx={{ maxWidth: '100%' }} />}
              {group.cohort && <Chip size="small" icon={<CalendarDays size={14} />} label={`Khóa ${group.cohort}`} />}
            </Stack>
          )}

          {group.description && (
            <Typography sx={{ mt: 2, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{group.description}</Typography>
          )}
        </Box>

        {group.canViewContent && (
          <Tabs value={tab} onChange={(_, v) => setSearchParams({ tab: v })} variant="scrollable"
                allowScrollButtonsMobile sx={{ px: { xs: 0.5, sm: 1.5 }, borderTop: 1, borderColor: 'divider' }}>
            <Tab value="posts" label="Bài viết" />
            <Tab value="members" label="Thành viên" />
            <Tab value="documents" label="Tài liệu" />
            <Tab value="deadlines" label="Hạn nộp" />
            {canModerate && (
              <Tab value="requests" label={
                <Badge badgeContent={group.pendingCount} color="error" sx={{ pr: group.pendingCount ? 1.75 : 0 }}>
                  Yêu cầu
                </Badge>
              } />
            )}
            {canModerate && <Tab value="bans" label="Đã cấm" />}
          </Tabs>
        )}
      </Paper>

      {!group.canViewContent ? (
        <Alert severity="info" icon={<Lock size={18} />} sx={{ mt: 2 }}>
          Đây là nhóm riêng tư. Hãy tham gia để xem bài viết, thành viên và tài liệu của nhóm.
        </Alert>
      ) : (
        <Box sx={{ mt: 2 }}>
          {tab === 'posts' && (
            <Stack spacing={2} sx={{ maxWidth: 680, mx: 'auto' }}>
              {group.myStatus === 'JOINED' && <ComposerTrigger groupId={group.id} />}
              {/* Pinned announcements first (at most 3), then everything else without repeating them */}
              {pinned.map((post) => <PostCard key={`pinned-${post.id}`} post={post} hideGroup />)}
              <PostList query={posts} hideGroup emptyText="Nhóm chưa có bài viết nào."
                        exclude={pinnedIds.size ? pinnedIds : undefined} />
            </Stack>
          )}
          {tab === 'members' && <Paper sx={{ overflow: 'hidden' }}><GroupMembersTab group={group} /></Paper>}
          {tab === 'documents' && <Paper sx={{ overflow: 'hidden' }}><GroupDocumentsTab group={group} /></Paper>}
          {tab === 'deadlines' && <Paper sx={{ overflow: 'hidden' }}><GroupDeadlinesTab group={group} /></Paper>}
          {tab === 'requests' && <Paper sx={{ overflow: 'hidden' }}><GroupRequestsTab group={group} /></Paper>}
          {tab === 'bans' && <Paper sx={{ overflow: 'hidden' }}><GroupBansTab group={group} /></Paper>}
        </Box>
      )}
    </Box>
  );
}
