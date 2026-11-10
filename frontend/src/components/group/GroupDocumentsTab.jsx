import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert, Box, Button, CircularProgress, Link, List, ListItem, ListItemIcon, ListItemText, Stack, Typography,
} from '@mui/material';
import InsertDriveFileIcon from '@mui/icons-material/InsertDriveFile';
import { fileApi } from '../../api/fileApi';
import { useGroupDocuments } from '../../hooks/useGroups';
import { formatSize } from '../../utils/format';
import { getErrorMessage } from '../../utils/errors';

export default function GroupDocumentsTab({ group }) {
  const query = useGroupDocuments(group.id);
  const [error, setError] = useState('');

  if (query.isLoading) return <Box sx={{ textAlign: 'center', py: 4 }}><CircularProgress /></Box>;
  if (query.isError) return <Alert severity="error">{getErrorMessage(query.error)}</Alert>;
  const docs = query.data.pages.flatMap((p) => p.items);
  if (docs.length === 0) return <Typography color="text.secondary" sx={{ py: 3 }}>Nhóm chưa có tài liệu nào.</Typography>;

  const download = (doc) =>
    fileApi.download(doc.fileId, doc.originalName).catch(() => setError('Không thể tải tệp, vui lòng thử lại'));

  return (
    <>
      {error && <Alert severity="error" sx={{ mb: 1 }}>{error}</Alert>}
      <List>
        {docs.map((doc) => (
          <ListItem key={doc.fileId} divider
            secondaryAction={
              <Stack direction="row" spacing={1}>
                <Button size="small" component={RouterLink} to={`/posts/${doc.postId}`}>Xem bài viết</Button>
                <Button size="small" variant="outlined" onClick={() => download(doc)}>Tải xuống</Button>
              </Stack>
            }>
            <ListItemIcon><InsertDriveFileIcon /></ListItemIcon>
            <ListItemText
              primary={doc.originalName}
              secondary={
                <>
                  {formatSize(doc.size)} · {doc.anonymous
                    ? doc.uploader.fullName
                    : <Link component={RouterLink} to={`/users/${doc.uploader.id}`}>{doc.uploader.fullName}</Link>} · {new Date(doc.postedAt).toLocaleDateString('vi-VN')}
                </>
              } />
          </ListItem>
        ))}
      </List>
      {query.hasNextPage && (
        <Box sx={{ textAlign: 'center' }}><Button onClick={() => query.fetchNextPage()}>Xem thêm</Button></Box>
      )}
    </>
  );
}
