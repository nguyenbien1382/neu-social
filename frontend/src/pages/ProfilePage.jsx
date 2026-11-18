import { useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { Alert, Avatar, Box, Button, Chip, Paper, Stack, Typography } from '@mui/material';
import {
  Building2, CalendarDays, Flag, GraduationCap, Lock, MessageCircle, Pencil, UserRoundX, Users,
} from 'lucide-react';
import { useProfile } from '../hooks/useProfile';
import { useRelationship } from '../hooks/useSocial';
import { useUserPosts } from '../hooks/usePosts';
import { useOpenDirect } from '../hooks/useChat';
import RelationshipActions from '../components/RelationshipActions';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostList from '../components/post/PostList';
import ReportDialog from '../components/report/ReportDialog';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/States';
import { getErrorMessage } from '../utils/errors';

const VISIBILITY_LABEL = {
  PUBLIC: 'Công khai',
  FRIENDS: 'Bạn bè',
  PRIVATE: 'Chỉ mình tôi',
};

function Stat({ value, label }) {
  return (
    <Typography variant="body2" color="text.secondary">
      <Box component="span" sx={{ fontWeight: 700, color: 'secondary.main', mr: 0.5 }}>{value}</Box>
      {label}
    </Typography>
  );
}

export default function ProfilePage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { data: profile, isLoading, isError, error } = useProfile(id);
  const { data: rel } = useRelationship(id);
  const posts = useUserPosts(id, Boolean(rel) && rel.status !== 'BLOCKED');
  const openDirect = useOpenDirect();
  const [reporting, setReporting] = useState(false);

  const successMessage = location.state?.message;   // set by EditProfilePage after saving

  // States: loading, 404, other errors
  if (isLoading) return <LoadingState />;
  if (isError) {
    const notFound = error?.response?.status === 404;
    return (
      <Paper sx={{ maxWidth: 800, mx: 'auto' }}>
        {notFound
          ? <EmptyState icon={UserRoundX} title="Không tìm thấy người dùng"
                        description="Liên kết có thể không đúng hoặc tài khoản này không còn tồn tại." />
          : <ErrorState error={error} />}
      </Paper>
    );
  }

  // Facts under the name. Empty fields are skipped, so "null" never appears.
  const details = [
    [GraduationCap, profile.major?.name],
    [Building2, profile.faculty?.name],
    [Users, profile.className && `Lớp ${profile.className}`],
    [CalendarDays, profile.cohort && `Khóa ${profile.cohort}`],
  ].filter(([, text]) => Boolean(text));

  return (
    <Box sx={{ maxWidth: 800, mx: 'auto' }}>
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

        <Box sx={{ px: { xs: 2, sm: 3 }, pb: 3 }}>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={{ xs: 1.5, sm: 2.5 }}
                 sx={{ alignItems: { xs: 'center', sm: 'flex-end' }, mt: { xs: '-56px', sm: '-60px' } }}>
            <Avatar src={profile.avatarUrl ?? undefined}
                    sx={{ width: { xs: 112, sm: 124 }, height: { xs: 112, sm: 124 }, fontSize: 46,
                          border: 4, borderColor: 'background.paper', boxShadow: 1, flexShrink: 0 }}>
              {profile.fullName?.[0]}
            </Avatar>

            <Box sx={{ flexGrow: 1, minWidth: 0, textAlign: { xs: 'center', sm: 'left' }, pb: { sm: 0.5 } }}>
              <Typography variant="h5" component="h1" sx={{ overflowWrap: 'anywhere' }}>{profile.fullName}</Typography>
              {rel && (
                <Stack direction="row" spacing={2} useFlexGap
                       sx={{ mt: 0.5, flexWrap: 'wrap', justifyContent: { xs: 'center', sm: 'flex-start' } }}>
                  <Stat value={rel.friendCount} label="bạn bè" />
                  <Stat value={rel.followerCount} label="người theo dõi" />
                  <Stat value={rel.followingCount} label="đang theo dõi" />
                </Stack>
              )}
            </Box>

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
                <RelationshipActions userId={profile.id} />
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                  {rel && rel.status !== 'BLOCKED' && (
                    <Button variant="outlined" startIcon={<MessageCircle size={17} />}
                            disabled={openDirect.isPending} onClick={() => openDirect.mutate(profile.id)}>
                      Nhắn tin
                    </Button>
                  )}
                  <Button color="inherit" size="small" startIcon={<Flag size={15} />}
                          onClick={() => setReporting(true)} sx={{ color: 'text.secondary' }}>
                    Báo cáo
                  </Button>
                </Stack>
                {openDirect.isError && <Alert severity="error">{getErrorMessage(openDirect.error)}</Alert>}
                <ReportDialog open={reporting} onClose={() => setReporting(false)}
                              targetType="USER" targetId={profile.id} />
              </Stack>
            )}
          </Stack>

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
      </Paper>

      {rel && rel.status !== 'BLOCKED' && (
        <Stack spacing={2} sx={{ mt: 3 }}>
          <Typography variant="h6" component="h2">Bài viết</Typography>
          {profile.owner && <ComposerTrigger />}
          <PostList query={posts} emptyText="Chưa có bài viết nào." />
        </Stack>
      )}
    </Box>
  );
}
