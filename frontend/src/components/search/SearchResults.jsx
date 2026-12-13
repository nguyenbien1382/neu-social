import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import { Alert, Avatar, Box, Button, Chip, Link, Paper, Stack, Typography } from '@mui/material';
import { Download, FileText, SearchX } from 'lucide-react';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import { fileApi } from '../../api/fileApi';
import { getBlobErrorMessage } from '../../utils/errors';
import { formatSize } from '../../utils/format';
import { PdfPreviewButton } from '../ui/PdfPreview';

export function UserResult({ item }) {
  const { user, friend } = item;
  return (
    <Paper component={RouterLink} to={`/users/${user.id}`}
           sx={{ p: 1.5, display: 'flex', alignItems: 'center', gap: 1.5, textDecoration: 'none', color: 'inherit',
                 transition: 'border-color 160ms, box-shadow 160ms',
                 '&:hover': { borderColor: 'primary.light', boxShadow: 3 } }}>
      <Avatar src={user.avatarUrl ?? undefined} sx={{ width: 44, height: 44 }}>{user.fullName?.[0]}</Avatar>
      <Typography noWrap sx={{ flex: 1, minWidth: 0, fontWeight: 600, color: 'secondary.main' }}>{user.fullName}</Typography>
      {friend && <Chip size="small" color="primary" label="Bạn bè" />}
    </Paper>
  );
}

export function DocumentResult({ item }) {
  const [error, setError] = useState('');
  const [downloading, setDownloading] = useState(false);
  // The download endpoint needs the Bearer token, so it goes through the Phase 4 helper
  const download = async () => {
    if (downloading) return;
    setError('');
    setDownloading(true);
    try {
      await fileApi.download(item.fileId, item.originalName);
    } catch (err) {
      setError(await getBlobErrorMessage(err, 'Không thể tải tệp, vui lòng thử lại'));
    } finally {
      setDownloading(false);
    }
  };

  return (
    <Paper sx={{ p: 1.5 }}>
      <Box sx={{ display: 'flex', alignItems: 'center', flexWrap: 'wrap', columnGap: 1.5, rowGap: 1 }}>
        <Box sx={{ width: 44, height: 44, borderRadius: 2.5, flexShrink: 0, display: 'grid', placeItems: 'center',
                   bgcolor: 'surface.sage', color: 'primary.dark' }}>
          <FileText size={21} />
        </Box>
        <Box sx={{ flex: '1 1 200px', minWidth: 0 }}>
          <Typography noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>{item.originalName}</Typography>
          <Typography variant="body2" color="text.secondary">
            {/* An anonymous uploader comes back as the "Ẩn danh" placeholder with no id: no link */}
            {formatSize(item.size)} · {item.uploader?.fullName} ·{' '}
            {new Date(item.postedAt).toLocaleDateString('vi-VN')} ·{' '}
            <Link component={RouterLink} to={`/posts/${item.postId}`}>Xem bài viết</Link>
          </Typography>
        </Box>
        <Stack direction="row" spacing={1} sx={{ ml: 'auto' }}>
          <PdfPreviewButton fileId={item.fileId} name={item.originalName} />
          <Button size="small" variant="outlined" startIcon={<Download size={15} />}
                  disabled={downloading} onClick={download}>
            {downloading ? 'Đang tải...' : 'Tải xuống'}
          </Button>
        </Stack>
      </Box>
      {error && <Alert severity="error" sx={{ mt: 1 }}>{error}</Alert>}
    </Paper>
  );
}

/** One infinite list of results: loading, error, empty state, items, "Xem thêm". */
export function ResultList({ query, render }) {
  const items = query.data?.pages.flatMap((p) => p.items) ?? [];

  if (query.isLoading) return <LoadingState label="Đang tìm kiếm..." />;
  if (query.isError) return <Paper><ErrorState error={query.error} onRetry={() => query.refetch()} /></Paper>;
  if (items.length === 0) {
    return (
      <Paper>
        <EmptyState icon={SearchX} title="Không tìm thấy kết quả"
                    description="Hãy thử từ khóa khác hoặc bỏ bớt bộ lọc." />
      </Paper>
    );
  }

  return (
    <>
      <Stack spacing={1.5}>{items.map(render)}</Stack>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', mt: 2.5 }}>
          <Button variant="outlined" onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>Xem thêm</Button>
        </Box>
      )}
    </>
  );
}
