import { useState } from 'react';
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { Alert, Avatar, Box, Button, Chip, Link, Paper, Stack, Tab, Tabs, Typography } from '@mui/material';
import {
  Building2, CalendarDays, GraduationCap, Lock, MessageCircle, Pencil, UserRoundX, Users,
} from 'lucide-react';
import { useProfile } from '../hooks/useProfile';
import { useRelationship } from '../hooks/useSocial';
import { useUserPosts } from '../hooks/usePosts';
import { useOpenDirect } from '../hooks/useChat';
import RelationshipActions from '../components/RelationshipActions';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostList from '../components/post/PostList';
import ReportDialog from '../components/report/ReportDialog';
import PeopleDialog from '../components/people/PeopleDialog';
import { AboutSection, FriendsSection, PhotosSection } from '../components/profile/ProfileSections';
import PageTitle from '../components/ui/PageTitle';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/States';
import { getErrorMessage } from '../utils/errors';

// Kept in the URL (?tab=photos), so a reload or the back button returns to the same tab
const TABS = [['all', 'Tất cả'], ['photos', 'Ảnh'], ['friends', 'Bạn bè'], ['about', 'Giới thiệu']];

const VISIBILITY_LABEL = {
  PUBLIC: 'Công khai',
  FRIENDS: 'Bạn bè',
  PRIVATE: 'Chỉ mình tôi',
};

/** A count under the name; clicking it opens that list */
function Stat({ value, label, onClick }) {
  return (
    <Link component="button" type="button" variant="body2" color="text.secondary" underline="hover" onClick={onClick}>
      <Box component="span" sx={{ fontWeight: 700, color: 'secondary.main', mr: 0.5 }}>{value}</Box>
      {label}
    </Link>
  );
}

export default function ProfilePage() {
  const { id } = useParams();
  return <ProfileView key={id} id={id} />;
}

function ProfileView({ id }) {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams, setSearchParams] = useSearchParams();
  const { data: profile, isLoading, isError, error, refetch } = useProfile(id);
  const { data: rel } = useRelationship(id);
  const posts = useUserPosts(id, Boolean(rel) && rel.status !== 'BLOCKED');
  const openDirect = useOpenDirect();
  const [reporting, setReporting] = useState(false);
  const [peopleKind, setPeopleKind] = useState(null);   // open tab of the friends / followers dialog

  const successMessage = location.state?.message;   // set by EditProfilePage after saving

  // States: loading, 404 / invalid ID, other errors
  if (isLoading) return <LoadingState />;
  if (isError || !profile) {
    const notFound = !error || error?.response?.status === 404;
    return (
      <Paper sx={{ maxWidth: 800, mx: 'auto' }}>
        <PageTitle>{notFound ? 'Không tìm thấy người dùng' : 'Lỗi tải trang cá nhân'}</PageTitle>
        {notFound
          ? <EmptyState icon={UserRoundX} title="Không tìm thấy người dùng"
                        description="Liên kết có thể không đúng hoặc tài khoản này không còn tồn tại." />
          : <ErrorState error={error} onRetry={refetch} />}
      </Paper>
    );
  }

  // The tabs (and the posts) aren't shown to someone you blocked or who blocked you
  const showSections = Boolean(rel) && rel.status !== 'BLOCKED';
  const tab = TABS.some(([k]) => k === searchParams.get('tab')) ? searchParams.get('tab') : 'all';

  // Facts under the name. Empty fields are skipped, so "null" never appears.
  const details = [
    [GraduationCap, profile.major?.name],
    [Building2, profile.faculty?.name],
    [Users, profile.className && `Lớp ${profile.className}`],
    [CalendarDays, profile.cohort && `Khóa ${profile.cohort}`],
  ].filter(([, text]) => Boolean(text));

  return (
    <Box sx={{ maxWidth: 800, mx: 'auto' }}>
      <PageTitle>{profile.fullName}</PageTitle>
      {successMessage && <Alert severity="success" sx={{ mb: 2 }}>{successMessage}</Alert>}

      <Paper sx={{ overflow: 'hidden' }}>
        {/* Cover: campus colours, no photo needed */}
        <Box aria-hidden
             sx={{ height: { xs: 104, sm: 140 }, position: 'relative', overflow: 'hidden',
                   background: (t) => t.gradients.profile }}>
          <Box sx={{ position: 'absolute', width: 220, height: 220, borderRadius: '50%', right: -60, top: -110,
                     bgcolor: 'common.white', opacity: 0.08 }} />
          <Box sx={{ position: 'absolute', width: 140, height: 140, borderRadius: '50%', right: 110, bottom: -90,
                     bgcolor: 'common.white', opacity: 0.06 }} />
        </Box>

        {/* position: relative so this part paints above the cover it overlaps (the cover is positioned too) */}
        <Box sx={{ position: 'relative', px: { xs: 2, sm: 3 }, pb: 3 }}>
          {/* Row 1: the avatar overlapping the cover, the buttons on the right below the cover.
              The name gets its own row underneath, so long names and many buttons never squeeze each other. */}
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={{ xs: 1.5, sm: 2.5 }}
                 sx={{ alignItems: { xs: 'center', sm: 'flex-end' }, justifyContent: 'space-between',
                       mt: { xs: '-56px', sm: '-60px' } }}>
            <Avatar src={profile.avatarUrl ?? undefined}
                    sx={{ width: { xs: 112, sm: 124 }, height: { xs: 112, sm: 124 }, fontSize: 46,
                          border: 4, borderColor: 'background.paper', boxShadow: 1, flexShrink: 0 }}>
              {profile.fullName?.[0]}
            </Avatar>

            {/* Owner: edit button and visibility chip */}
            {profile.owner && (
              <Stack spacing={1} sx={{ alignItems: { xs: 'center', sm: 'flex-end' }, flexShrink: 0 }}>
                <Button variant="contained" startIcon={<Pencil size={16} />} onClick={() => navigate('/profile/edit')}>
                  Chỉnh sửa hồ sơ
                </Button>
                <Chip size="small" variant="outlined" icon={<Lock size={13} />}
                      label={`Hồ sơ: ${VISIBILITY_LABEL[profile.visibility] ?? profile.visibility}`} />
              </Stack>
            )}

            {!profile.owner && (
              <Stack spacing={1} sx={{ alignItems: { xs: 'center', sm: 'flex-end' }, flexShrink: 0 }}>
                {/* One row: Kết bạn · Theo dõi · Nhắn tin · ⋯ (Hủy kết bạn, Báo cáo, Chặn) */}
                <RelationshipActions
                  userId={profile.id}
                  onReport={() => setReporting(true)}
                  extraButtons={rel && rel.status !== 'BLOCKED' && (
                    <Button variant="outlined" startIcon={<MessageCircle size={17} />}
                            disabled={openDirect.isPending} onClick={() => openDirect.mutate(profile.id)}>
                      Nhắn tin
                    </Button>
                  )} />
                {openDirect.isError && <Alert severity="error">{getErrorMessage(openDirect.error)}</Alert>}
                <ReportDialog open={reporting} onClose={() => setReporting(false)}
                              targetType="USER" targetId={profile.id} />
              </Stack>
            )}
          </Stack>

          {/* Row 2: name and counts, full width */}
          <Box sx={{ mt: { xs: 2, sm: 1.5 }, textAlign: { xs: 'center', sm: 'left' } }}>
            <Typography variant="h5" component="h1" sx={{ overflowWrap: 'anywhere' }}>{profile.fullName}</Typography>
            {rel && rel.status !== 'BLOCKED' && (
              <Stack direction="row" spacing={2} useFlexGap
                     sx={{ mt: 0.5, flexWrap: 'wrap', justifyContent: { xs: 'center', sm: 'flex-start' } }}>
                <Stat value={rel.friendCount} label="bạn bè"
                      onClick={() => (showSections ? setSearchParams({ tab: 'friends' }, { replace: true }) : setPeopleKind('friends'))} />
                <Stat value={rel.followerCount} label="người theo dõi" onClick={() => setPeopleKind('followers')} />
                <Stat value={rel.followingCount} label="đang theo dõi" onClick={() => setPeopleKind('following')} />
                {!profile.owner && rel.mutualFriendCount > 0 && (
                  <Stat value={rel.mutualFriendCount} label="bạn chung" onClick={() => setPeopleKind('mutual-friends')} />
                )}
              </Stack>
            )}
          </Box>

          {/* restricted: only name and avatar are available */}
          {!profile.restricted && details.length > 0 && (
            <Stack direction="row" useFlexGap
                   sx={{ flexWrap: 'wrap', gap: 1, mt: 2.5, justifyContent: { xs: 'center', sm: 'flex-start' } }}>
              {details.map(([Icon, text]) => (
                <Chip key={text} icon={<Icon size={15} />} label={text}
                      sx={{ maxWidth: '100%', '& .MuiChip-icon': { color: 'primary.dark', ml: 1 } }} />
              ))}
            </Stack>
          )}

          {!profile.restricted && profile.bio && (
            <Typography sx={{ mt: 2, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere',
                              textAlign: { xs: 'center', sm: 'left' } }}>
              {profile.bio}
            </Typography>
          )}

          {profile.restricted && (
            <Alert severity="info" icon={<Lock size={18} />} sx={{ mt: 2.5 }}>
              Người dùng này đã giới hạn quyền xem hồ sơ.
            </Alert>
          )}
        </Box>

        {showSections && (
          <Tabs value={tab} onChange={(_, v) => setSearchParams(v === 'all' ? {} : { tab: v }, { replace: true })}
                variant="scrollable" allowScrollButtonsMobile aria-label="Nội dung trang cá nhân"
                sx={{ px: { xs: 0.5, sm: 1.5 }, borderTop: 1, borderColor: 'divider' }}>
            {TABS.map(([value, label]) => <Tab key={value} value={value} label={label} />)}
          </Tabs>
        )}
      </Paper>

      <PeopleDialog userId={profile.id} name={profile.fullName} kind={peopleKind} onKindChange={setPeopleKind}
                    onClose={() => setPeopleKind(null)} showMutual={!profile.owner} />

      {showSections && (
        <Box sx={{ mt: 2 }}>
          {tab === 'all' && (
            <Stack spacing={2}>
              {profile.owner && <ComposerTrigger />}
              <PostList query={posts} emptyText="Chưa có bài viết nào." />
            </Stack>
          )}
          {tab === 'photos' && <PhotosSection userId={profile.id} />}
          {tab === 'friends' && <FriendsSection profile={profile} mutualCount={rel.mutualFriendCount ?? 0} />}
          {tab === 'about' && <AboutSection profile={profile} />}
        </Box>
      )}
    </Box>
  );
}
