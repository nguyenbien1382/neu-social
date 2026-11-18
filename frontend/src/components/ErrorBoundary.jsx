import { Component } from 'react';
import { Box, Button, Paper, Stack } from '@mui/material';
import { RefreshCw, TriangleAlert } from 'lucide-react';
import { EmptyState } from './ui/States';

// After a new version is deployed, the old page asks for code files that no longer exist
const isChunkError = (error) =>
  /dynamically imported module|Importing a module script failed|error loading dynamically imported module/i
    .test(error?.message ?? '');

/**
 * Catches a crash in the part of the page it wraps and shows a way out, instead of leaving the whole
 * app blank. Give it a `resetKey` (e.g. the current path) so moving to another page clears the error.
 */
export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { error: null, resetKey: props.resetKey };
  }

  static getDerivedStateFromError(error) {
    return { error };
  }

  static getDerivedStateFromProps(props, state) {
    // A new page: forget the previous page's error
    if (props.resetKey !== state.resetKey) return { error: null, resetKey: props.resetKey };
    return null;
  }

  componentDidCatch(error, info) {
    console.error('Lỗi giao diện:', error, info?.componentStack);
  }

  render() {
    const { error } = this.state;
    if (!error) return this.props.children;

    const outdated = isChunkError(error);
    return (
      <Box sx={{ maxWidth: 560, mx: 'auto', py: 4, px: 2 }}>
        <Paper>
          <EmptyState
            icon={TriangleAlert}
            title={outdated ? 'NEU Social vừa được cập nhật' : 'Đã có lỗi xảy ra'}
            description={outdated
              ? 'Tải lại trang để dùng phiên bản mới nhất.'
              : 'Phần này không hiển thị được. Hãy thử tải lại trang; nếu lỗi vẫn còn, hãy quay về trang chủ.'}
            action={(
              <Stack direction="row" spacing={1} sx={{ justifyContent: 'center' }}>
                <Button variant="contained" startIcon={<RefreshCw size={16} />} onClick={() => window.location.reload()}>
                  Tải lại trang
                </Button>
                {!outdated && <Button variant="outlined" onClick={() => window.location.assign('/')}>Về trang chủ</Button>}
              </Stack>
            )}
          />
        </Paper>
      </Box>
    );
  }
}
