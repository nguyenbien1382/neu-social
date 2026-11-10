import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert, Avatar, Box, Button, Chip, CircularProgress, Link, Paper, Stack, Typography,
} from '@mui/material';
import { fileApi } from '../../api/fileApi';
import { formatSize } from '../../utils/format';
import { getErrorMessage } from '../../utils/errors';

export function UserResult({ item }) {
  const { user, friend } = item;
  return (
    <Paper variant="outlined" component={RouterLink} to={`/users/${user.id}`}
           sx={{ p: 1.5, display: 'flex', alignItems: 'center', gap: 1.5, textDecoration: 'none', color: 'inherit' }}>
      <Avatar src={user.avatarUrl ?? undefined}>{user.fullName[0]}</Avatar>
      <Typography sx={{ flex: 1, fontWeight: 600 }}>{user.fullName}</Typography>
      {friend && <Chip size="small" label="Bạn bè" />}
    </Paper>
  );
}

export function DocumentResult({ item }) {
  const [error, setError] = useState('');
  // The download endpoint needs the Bearer token, so it goes through the Phase 4 helper
  const download = () => {
    setError('');
    fileApi.download(item.fileId, item.originalName).catch(() => setError('Không thể tải tệp, vui lòng thử lại'));
  };

  return (
    <Paper variant="outlined" sx={{ p: 1.5 }}>
      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.5 }}>
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Typography noWrap sx={{ fontWeight: 600 }}>{item.originalName}</Typography>
          <Typography variant="body2" color="text.secondary">
            {/* An anonymous uploader comes back as the "Ẩn danh" placeholder with no id: no link */}
            {formatSize(item.size)} · {item.uploader.fullName} ·{' '}
            {new Date(item.postedAt).toLocaleDateString('vi-VN')} ·{' '}
            <Link component={RouterLink} to={`/posts/${item.postId}`}>Xem bài viết</Link>
          </Typography>
        </Box>
        <Button size="small" onClick={download}>Tải xuống</Button>
      </Box>
      {error && <Alert severity="error" sx={{ mt: 1 }}>{error}</Alert>}
    </Paper>
  );
}

/** One infinite list of results: loading, error, empty state, items, "Xem thêm". */
export function ResultList({ query, render }) {
  const items = query.data?.pages.flatMap((p) => p.items) ?? [];

  if (query.isLoading) return <Box sx={{ textAlign: 'center', mt: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error">{getErrorMessage(query.error)}</Alert>;
  if (items.length === 0) return <Alert severity="info">Không tìm thấy kết quả</Alert>;

  return (
    <>
      <Stack spacing={1.5}>{items.map(render)}</Stack>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2 }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>Xem thêm</Button>
        </Box>
      )}
    </>
  );
}
