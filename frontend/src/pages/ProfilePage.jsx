import { useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  Alert, Avatar, Box, Button, Chip, CircularProgress, Paper, Stack, Typography,
} from '@mui/material';
import { useProfile } from '../hooks/useProfile';
import { useRelationship } from '../hooks/useSocial';
import { useUserPosts } from '../hooks/usePosts';
import { useOpenDirect } from '../hooks/useChat';
import RelationshipActions from '../components/RelationshipActions';
import ComposerTrigger from '../components/post/ComposerTrigger';
import PostList from '../components/post/PostList';
import { getErrorMessage } from '../utils/errors';

const VISIBILITY_LABEL = {
  PUBLIC: 'Công khai',
  FRIENDS: 'Bạn bè',
  PRIVATE: 'Chỉ mình tôi',
};

export default function ProfilePage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { data: profile, isLoading, isError, error } = useProfile(id);
  const { data: rel } = useRelationship(id);
  const posts = useUserPosts(id, Boolean(rel) && rel.status !== 'BLOCKED');
  const openDirect = useOpenDirect();

  const successMessage = location.state?.message;   // set by EditProfilePage after saving

  // States: loading, 404, other errors
  if (isLoading) {
    return <Box sx={{ textAlign: 'center', mt: 6 }}><CircularProgress /></Box>;
  }
  if (isError) {
    const notFound = error?.response?.status === 404;
    return (
      <Alert severity={notFound ? 'warning' : 'error'} sx={{ mt: 3 }}>
        {notFound ? 'Không tìm thấy người dùng' : getErrorMessage(error)}
      </Alert>
    );
  }

  // Lines under the name. Empty fields are skipped, so "null" never appears.
  const details = [
    profile.major?.name,
    profile.faculty?.name,
    profile.className && `Lớp ${profile.className}`,
    profile.cohort && `Khóa ${profile.cohort}`,
  ].filter(Boolean);

  return (
    <Box sx={{ maxWidth: 800, mx: 'auto', mt: 3 }}>
      {successMessage && <Alert severity="success" sx={{ mb: 2 }}>{successMessage}</Alert>}

      <Paper sx={{ p: 4 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={3} sx={{ alignItems: 'center' }}>
          <Avatar src={profile.avatarUrl ?? undefined} sx={{ width: 120, height: 120, fontSize: 48 }}>
            {profile.fullName?.[0]}
          </Avatar>

          <Box sx={{ flexGrow: 1, textAlign: { xs: 'center', sm: 'left' } }}>
            <Typography variant="h5">{profile.fullName}</Typography>

            {rel && (
              <Typography variant="body2" color="text.secondary">
                {rel.friendCount} bạn bè · {rel.followerCount} người theo dõi · đang theo dõi {rel.followingCount}
              </Typography>
            )}

            {/* restricted: only name and avatar are available */}
            {!profile.restricted && details.map((line) => (
              <Typography key={line} color="text.secondary">{line}</Typography>
            ))}

            {!profile.restricted && profile.bio && (
              <Typography sx={{ mt: 1.5, whiteSpace: 'pre-wrap' }}>{profile.bio}</Typography>
            )}
          </Box>

          {/* Owner: edit button and visibility chip */}
          {profile.owner && (
            <Stack spacing={1} sx={{ alignItems: 'flex-end' }}>
              <Button variant="contained" onClick={() => navigate('/profile/edit')}>
                Chỉnh sửa hồ sơ
              </Button>
              <Chip size="small" variant="outlined"
                    label={VISIBILITY_LABEL[profile.visibility] ?? profile.visibility} />
            </Stack>
          )}

          {!profile.owner && (
            <Stack spacing={1} sx={{ alignItems: 'flex-end' }}>
              <RelationshipActions userId={profile.id} />
              {rel && rel.status !== 'BLOCKED' && (
                <Button variant="outlined" disabled={openDirect.isPending}
                        onClick={() => openDirect.mutate(profile.id)}>
                  Nhắn tin
                </Button>
              )}
              {openDirect.isError && <Alert severity="error">{getErrorMessage(openDirect.error)}</Alert>}
            </Stack>
          )}
        </Stack>

        {profile.restricted && (
          <Alert severity="info" sx={{ mt: 3 }}>
            Người dùng này đã giới hạn quyền xem hồ sơ.
          </Alert>
        )}
      </Paper>

      {rel && rel.status !== 'BLOCKED' && (
        <Stack spacing={2} sx={{ mt: 2 }}>
          {profile.owner && <ComposerTrigger />}
          <Typography variant="h6">Bài viết</Typography>
          <PostList query={posts} emptyText="Chưa có bài viết nào." />
        </Stack>
      )}
    </Box>
  );
}