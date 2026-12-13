import { useEffect, useState } from 'react';
import {
  Alert, Box, Button, Dialog, DialogActions, DialogTitle, IconButton, Typography, useMediaQuery,
} from '@mui/material';
import { Download, Eye, X } from 'lucide-react';
import { fileApi } from '../../api/fileApi';
import { getBlobErrorMessage } from '../../utils/errors';
import { ErrorState, LoadingState } from './States';

const isPdf = (name) => /\.pdf$/i.test(name ?? '');

/**
 * "Xem trước" for a PDF attachment; renders nothing for other file types. `fileId` and `name` are the
 * file's id and original name. The PDF is fetched with the login token and shown in an <iframe>.
 */
export function PdfPreviewButton({ fileId, name, size = 'small' }) {
  const [open, setOpen] = useState(false);
  if (!isPdf(name)) return null;
  return (
    <>
      <Button size={size} startIcon={<Eye size={15} />} onClick={() => setOpen(true)}>Xem trước</Button>
      {open && <PdfPreviewDialog fileId={fileId} name={name} onClose={() => setOpen(false)} />}
    </>
  );
}

function PdfPreviewDialog({ fileId, name, onClose }) {
  const [url, setUrl] = useState(null);
  const [errorMsg, setErrorMsg] = useState('');
  const [downloading, setDownloading] = useState(false);
  const [downloadError, setDownloadError] = useState('');
  const fullScreen = useMediaQuery((t) => t.breakpoints.down('sm'));

  useEffect(() => {
    let objectUrl = null;
    let cancelled = false;
    fileApi.previewUrl(fileId)
      .then((u) => {
        objectUrl = u;
        if (cancelled) URL.revokeObjectURL(u);
        else setUrl(u);
      })
      .catch(async (e) => {
        const msg = await getBlobErrorMessage(e, 'Không mở được tệp PDF');
        if (!cancelled) setErrorMsg(msg);
      });
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [fileId]);

  const handleDownload = async () => {
    if (downloading) return;
    setDownloadError('');
    setDownloading(true);
    try {
      await fileApi.download(fileId, name);
    } catch (err) {
      setDownloadError(await getBlobErrorMessage(err, 'Không thể tải tệp, vui lòng thử lại'));
    } finally {
      setDownloading(false);
    }
  };

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="lg" fullScreen={fullScreen}
            slotProps={{ paper: { sx: { height: { sm: '90dvh' } } } }}>
      <DialogTitle sx={{ display: 'flex', alignItems: 'center', gap: 1, pr: 1 }}>
        <Typography variant="h6" component="span" noWrap sx={{ flex: 1, minWidth: 0 }}>{name}</Typography>
        <IconButton aria-label="Đóng" onClick={onClose}><X size={20} /></IconButton>
      </DialogTitle>
      {downloadError && <Alert severity="error" onClose={() => setDownloadError('')} sx={{ mx: 2, mb: 1 }}>{downloadError}</Alert>}
      <Box sx={{ flex: 1, minHeight: 0, bgcolor: 'surface.muted', display: 'flex' }}>
        {errorMsg && <Box sx={{ m: 'auto' }}><ErrorState message={errorMsg} /></Box>}
        {!errorMsg && !url && <Box sx={{ m: 'auto' }}><LoadingState label="Đang mở tệp..." /></Box>}
        {url && <Box component="iframe" src={url} title={name} sx={{ flex: 1, border: 0, width: '100%' }} />}
      </Box>
      <DialogActions>
        <Button startIcon={<Download size={16} />} disabled={downloading} onClick={handleDownload}>
          {downloading ? 'Đang tải...' : 'Tải xuống'}
        </Button>
        <Button variant="contained" onClick={onClose}>Đóng</Button>
      </DialogActions>
    </Dialog>
  );
}
