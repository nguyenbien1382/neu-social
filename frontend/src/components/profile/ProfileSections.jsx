import { useState } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
import {
  Avatar, Box, Button, ButtonBase, Chip, Paper, Skeleton, Stack, Typography,
} from '@mui/material';
import {
  Building2, CalendarDays, GraduationCap, Images, Lock, Pencil, Quote, Users,
} from 'lucide-react';
import { usePeopleList } from '../../hooks/useSocial';
import { useUserPhotos } from '../../hooks/useProfile';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';

// ---------- Giới thiệu ----------

function AboutRow({ icon: Icon, label, children }) {
  return (
    <Stack direction="row" spacing={1.5} sx={{ alignItems: 'flex-start', py: 1.5, '& + &': { borderTop: 1, borderColor: 'divider' } }}>
      <Box sx={{ width: 36, height: 36, borderRadius: 2, flexShrink: 0, display: 'grid', placeItems: 'center',
                 bgcolor: 'surface.sage', color: 'primary.dark' }}>
        <Icon size={18} />
      </Box>
      <Box sx={{ minWidth: 0 }}>
        <Typography variant="caption" color="text.secondary">{label}</Typography>
        <Typography sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{children}</Typography>
      </Box>
    </Stack>
  );
}

/** Everything the profile says about the person, one fact per row. */
export function AboutSection({ profile }) {
  const navigate = useNavigate();

  if (profile.restricted) {
    return (
      <Paper>
        <EmptyState icon={Lock} title="Thông tin đang được giới hạn"
                    description="Người dùng này chỉ cho một số người xem thông tin giới thiệu." />
      </Paper>
    );
  }

  const rows = [
    [GraduationCap, 'Chuyên ngành', profile.major?.name],
    [Building2, 'Khoa/Viện', profile.faculty?.name],
    [Users, 'Lớp', profile.className],
    [CalendarDays, 'Khóa', profile.cohort && `K${profile.cohort}`],
    [Quote, 'Giới thiệu bản thân', profile.bio],
  ].filter(([, , value]) => Boolean(value));

  return (
    <Paper sx={{ p: { xs: 2, sm: 3 } }}>
      <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 0.5 }}>
        <Typography variant="h6" component="h2">Giới thiệu</Typography>
        {profile.owner && (
          <Button size="small" startIcon={<Pencil size={15} />} onClick={() => navigate('/profile/edit')}>
            Chỉnh sửa
          </Button>
        )}
      </Stack>
      {rows.length === 0 ? (
        <Typography color="text.secondary" sx={{ py: 2 }}>
          {profile.owner
            ? 'Bạn chưa thêm thông tin nào. Thêm chuyên ngành, lớp và vài dòng giới thiệu để bạn học dễ tìm thấy bạn.'
            : 'Người dùng này chưa thêm thông tin giới thiệu.'}
        </Typography>
      ) : (
        rows.map(([icon, label, value]) => <AboutRow key={label} icon={icon} label={label}>{value}</AboutRow>)
      )}
    </Paper>
  );
}

// ---------- Ảnh ----------

/**
 * Pictures from the person's posts (GET /users/{id}/photos), newest first, 24 at a time.
 * Clicking one opens the post it belongs to.
 */
export function PhotosSection({ userId }) {
  const query = useUserPhotos(userId);
  const photos = query.data?.pages.flatMap((p) => p.items) ?? [];

  if (query.isLoading) {
    return (
      <Paper sx={{ p: 2, display: 'grid', gridTemplateColumns: { xs: 'repeat(3, 1fr)', sm: 'repeat(4, 1fr)' }, gap: 0.75 }}>
        {[0, 1, 2, 3, 4, 5, 6, 7].map((i) => <Skeleton key={i} variant="rounded" sx={{ aspectRatio: '1', height: 'auto' }} />)}
      </Paper>
    );
  }
  if (query.isError) {
    // 404: blocked, or the account is no longer active. Same as what the posts tab would show.
    return query.error?.response?.status === 404
      ? <Paper><EmptyState icon={Images} title="Không xem được ảnh"
                           description="Bạn không xem được ảnh của người dùng này." /></Paper>
      : <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;
  }

  return (
    <Paper sx={{ p: { xs: 1.5, sm: 2 } }}>
      <Typography variant="h6" component="h2" sx={{ mb: 1.5, px: 0.5 }}>Ảnh</Typography>
      {photos.length === 0 ? (
        <EmptyState compact icon={Images} title="Chưa có ảnh nào" description="Ảnh trong các bài viết sẽ xuất hiện ở đây." />
      ) : (
        <Box sx={{ display: 'grid', gridTemplateColumns: { xs: 'repeat(3, 1fr)', sm: 'repeat(4, 1fr)' }, gap: 0.75 }}>
          {photos.map(({ image, postId, postedAt }) => (
            <ButtonBase key={`${image.id}-${postId}`} component={RouterLink} to={`/posts/${postId}`}
                        aria-label={`Ảnh${postedAt ? ` đăng ngày ${new Date(postedAt).toLocaleDateString('vi-VN')}` : ''}, mở bài viết`}
                        title={postedAt ? new Date(postedAt).toLocaleDateString('vi-VN') : undefined}
                        sx={{ borderRadius: 2, overflow: 'hidden', aspectRatio: '1', bgcolor: 'surface.muted',
                              '@media (prefers-reduced-motion: no-preference)': {
                                '& img': { transition: 'transform 200ms' },
                                '&:hover img': { transform: 'scale(1.04)' },
                              } }}>
              <Box component="img" src={image.url} alt={image.originalName} loading="lazy" decoding="async"
                   sx={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }} />
            </ButtonBase>
          ))}
        </Box>
      )}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm ảnh'}
          </Button>
        </Box>
      )}
    </Paper>
  );
}

// ---------- Bạn bè ----------

/** The person's friends as cards; on someone else's profile, "Bạn chung" narrows to mutual friends. */
export function FriendsSection({ profile, mutualCount = 0 }) {
  const [kind, setKind] = useState('friends');
  const query = usePeopleList(profile.id, kind);
  const items = query.data?.pages.flatMap((p) => p.items) ?? [];
  const showMutual = !profile.owner && mutualCount > 0;

  return (
    <Paper sx={{ p: { xs: 1.5, sm: 2 } }}>
      <Stack direction="row" spacing={1} useFlexGap sx={{ alignItems: 'center', flexWrap: 'wrap', mb: 1.5, px: 0.5 }}>
        <Typography variant="h6" component="h2" sx={{ flex: 1 }}>Bạn bè</Typography>
        {showMutual && (
          <>
            <Chip label="Tất cả bạn bè" clickable color={kind === 'friends' ? 'primary' : 'default'}
                  onClick={() => setKind('friends')} />
            <Chip label={`Bạn chung (${mutualCount})`} clickable color={kind === 'mutual-friends' ? 'primary' : 'default'}
                  onClick={() => setKind('mutual-friends')} />
          </>
        )}
      </Stack>

      {query.isLoading && <LoadingState compact />}
      {query.isError && (query.error?.response?.status === 403
        ? <EmptyState compact icon={Lock} title="Danh sách bạn bè đang được giới hạn" />
        : <ErrorState compact error={query.error} onRetry={() => query.refetch()} />)}
      {query.data && items.length === 0 && <EmptyState compact icon={Users} title="Chưa có bạn bè nào" />}

      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, 1fr)' }, gap: 1 }}>
        {items.map(({ user }) => (
          <ButtonBase key={user.id} component={RouterLink} to={`/users/${user.id}`}
                      sx={{ justifyContent: 'flex-start', gap: 1.5, p: 1.25, borderRadius: 3, border: 1,
                            borderColor: 'divider', textAlign: 'left', transition: 'background-color 160ms, border-color 160ms',
                            '&:hover': { bgcolor: 'action.hover', borderColor: 'primary.light' } }}>
            <Avatar src={user.avatarUrl ?? undefined} sx={{ width: 52, height: 52, borderRadius: 3 }} variant="rounded">
              {user.fullName?.[0]}
            </Avatar>
            <Typography noWrap sx={{ fontWeight: 600, color: 'secondary.main', minWidth: 0 }}>{user.fullName}</Typography>
          </ButtonBase>
        ))}
      </Box>

      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </Paper>
  );
}
