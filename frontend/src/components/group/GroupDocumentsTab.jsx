import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert, Box, Button, Link, Stack, Typography,
} from '@mui/material';
import { Download, FileText, FolderOpen } from 'lucide-react';
import { EmptyState, ErrorState, LoadingState } from '../ui/States';
import { fileApi } from '../../api/fileApi';
import { getBlobErrorMessage } from '../../utils/errors';
import { useGroupDocuments } from '../../hooks/useGroups';
import { formatSize } from '../../utils/format';
import { PdfPreviewButton } from '../ui/PdfPreview';

export default function GroupDocumentsTab({ group }) {
  const query = useGroupDocuments(group.id);
  const [error, setError] = useState('');
  const [downloadingId, setDownloadingId] = useState(null);

  if (query.isLoading) return <LoadingState compact />;
  if (query.isError) return <ErrorState compact error={query.error} onRetry={() => query.refetch()} />;
  const docs = query.data.pages.flatMap((p) => p.items);
  if (docs.length === 0) {
    return <EmptyState compact icon={FolderOpen} title="Nhóm chưa có tài liệu nào"
                       description="Tài liệu đính kèm trong bài viết của nhóm sẽ được gom lại ở đây." />;
  }

  const download = async (doc) => {
    if (downloadingId === doc.fileId) return;
    setError('');
    setDownloadingId(doc.fileId);
    try {
      await fileApi.download(doc.fileId, doc.originalName);
    } catch (err) {
      setError(await getBlobErrorMessage(err, 'Không thể tải tệp, vui lòng thử lại'));
    } finally {
      setDownloadingId(null);
    }
  };

  return (
    <>
      {error && <Alert severity="error" sx={{ m: 1.5 }}>{error}</Alert>}
      {docs.map((doc) => (
        <Box key={doc.fileId}
             sx={{ display: 'flex', alignItems: 'center', flexWrap: 'wrap', columnGap: 1.5, rowGap: 1,
                   px: { xs: 1.5, sm: 2 }, py: 1.25, '& + &': { borderTop: 1, borderColor: 'divider' } }}>
          <Box sx={{ width: 40, height: 40, borderRadius: 2, flexShrink: 0, display: 'grid', placeItems: 'center',
                     bgcolor: 'surface.sage', color: 'primary.dark' }}>
            <FileText size={20} />
          </Box>
          <Box sx={{ flex: '1 1 180px', minWidth: 0 }}>
            <Typography variant="body2" noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>
              {doc.originalName}
            </Typography>
            <Typography variant="caption" color="text.secondary" component="div">
              {formatSize(doc.size)} · {doc.anonymous || !doc.uploader?.id
                ? doc.uploader?.fullName
                : <Link component={RouterLink} to={`/users/${doc.uploader.id}`}>{doc.uploader.fullName}</Link>} · {new Date(doc.postedAt).toLocaleDateString('vi-VN')}
            </Typography>
          </Box>
          <Stack direction="row" spacing={1} sx={{ ml: 'auto' }}>
            <Button size="small" component={RouterLink} to={`/posts/${doc.postId}`}>Xem bài viết</Button>
            <PdfPreviewButton fileId={doc.fileId} name={doc.originalName} />
            <Button size="small" variant="outlined" startIcon={<Download size={15} />}
                    disabled={downloadingId === doc.fileId} onClick={() => download(doc)}>
              {downloadingId === doc.fileId ? 'Đang tải...' : 'Tải xuống'}
            </Button>
          </Stack>
        </Box>
      ))}
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center', py: 1.5, borderTop: 1, borderColor: 'divider' }}>
          <Button onClick={() => query.fetchNextPage()} disabled={query.isFetchingNextPage}>
            {query.isFetchingNextPage ? 'Đang tải...' : 'Xem thêm'}
          </Button>
        </Box>
      )}
    </>
  );
}
