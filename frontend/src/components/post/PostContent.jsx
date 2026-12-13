import { useEffect, useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Alert, Box, Button, ButtonBase, Chip, Dialog, Divider, IconButton, Stack, Typography,
} from '@mui/material';
import {
  BookOpen, ChevronLeft, ChevronRight, CircleCheck, CircleHelp, Download, FileText, Pin, X,
} from 'lucide-react';
import { fileApi } from '../../api/fileApi';
import { getBlobErrorMessage } from '../../utils/errors';
import { formatRelative } from '../../utils/time';
import { formatSize, POST_VISIBILITY } from '../../utils/format';
import { truncateRich } from '../../utils/richText';
import { AuthorAvatar, AuthorLink } from './Author';
import PostPoll from './PostPoll';
import RichText from '../ui/RichText';
import { PdfPreviewButton } from '../ui/PdfPreview';
import CommentSection from './CommentSection';

const PREVIEW_LENGTH = 400;

const ARROW_SX = {
  position: 'absolute', top: '50%', transform: 'translateY(-50%)',
  color: 'common.white', bgcolor: 'overlay.main', '&:hover': { bgcolor: 'overlay.strong' },
};

/** Question / solved / course / pinned labels above a post's text. */
export function PostBadges({ post, sx }) {
  const isQuestion = post.postType === 'QUESTION';
  if (!isQuestion && !post.course && !post.pinned) return null;
  return (
    <Stack direction="row" useFlexGap sx={{ flexWrap: 'wrap', gap: 1, mb: 1, ...sx }}>
      {post.pinned && <Chip size="small" color="primary" variant="outlined" icon={<Pin size={13} />} label="Đã ghim" />}
      {isQuestion && <Chip size="small" color="warning" icon={<CircleHelp size={14} />} label="Câu hỏi" />}
      {isQuestion && (post.acceptedCommentId
        ? <Chip size="small" color="success" icon={<CircleCheck size={14} />} label="Đã giải quyết" />
        : <Chip size="small" variant="outlined" label="Chưa có câu trả lời được chọn" />)}
      {post.course && (
        <Chip size="small" variant="outlined" clickable component={RouterLink} to={`/courses/${post.course.id}`}
              icon={<BookOpen size={13} />} label={`${post.course.code} - ${post.course.name}`}
              sx={{ maxWidth: '100%' }} />
      )}
    </Stack>
  );
}

export default function PostContent({ post, full = false, priority = false }) {
  const [expanded, setExpanded] = useState(full);
  const images = post.attachments.filter((a) => a.fileType === 'IMAGE');
  const documents = post.attachments.filter((a) => a.fileType === 'DOCUMENT');
  const short = truncateRich(post.content, PREVIEW_LENGTH);    // null when the text is short already
  const isLong = short !== null;
  const text = isLong && !expanded ? short : post.content;

  return (
    <>
      <Box sx={{ px: 2, pb: 1.5 }}>
        <PostBadges post={post} />
        <RichText text={text} />
        {isLong && !full && (
          <Button size="small" sx={{ px: 0 }} onClick={() => setExpanded((v) => !v)}>
            {expanded ? 'Thu gọn' : 'Xem thêm'}
          </Button>
        )}
        {post.tags.length > 0 && (
          <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.75, mt: 1.25 }}>
            {post.tags.map((t) => <Chip key={t.id} size="small" label={`#${t.name}`} />)}
          </Stack>
        )}
      </Box>
      {post.poll && <PostPoll post={post} />}
      <PostImages images={images} post={post} priority={priority} />
      <PostDocuments documents={documents} />
    </>
  );
}

function PostImages({ images, post, priority = false }) {
  const [viewIndex, setViewIndex] = useState(null);   // index into all images, not just the 4 shown
  const viewing = viewIndex === null ? null : images[viewIndex];

  // Left/Right arrow keys move between images while the viewer is open
  useEffect(() => {
    if (viewIndex === null) return undefined;
    const onKey = (e) => {
      if (e.target?.closest?.('input, textarea')) return;   // moving the cursor in a comment box
      if (e.key === 'ArrowLeft') setViewIndex((i) => Math.max(0, i - 1));
      if (e.key === 'ArrowRight') setViewIndex((i) => Math.min(images.length - 1, i + 1));
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [viewIndex, images.length]);

  // Load the neighbours of the open image so the arrows switch instantly
  useEffect(() => {
    if (viewIndex === null) return;
    [viewIndex - 1, viewIndex + 1].forEach((i) => {
      if (images[i]) new Image().src = images[i].url;
    });
  }, [viewIndex, images]);

  if (images.length === 0) return null;
  const shown = images.slice(0, 4);
  const extra = images.length - shown.length;

  return (
    <Box sx={{ display: 'grid', gridTemplateColumns: shown.length === 1 ? '1fr' : '1fr 1fr', gap: 0.5 }}>
      {shown.map((img, index) => (
        <ButtonBase key={img.id} component="button" type="button" onClick={() => setViewIndex(index)}
                    aria-label={extra > 0 && index === shown.length - 1
                      ? `Xem tất cả ${images.length} ảnh`
                      : `Xem ảnh ${index + 1} / ${images.length}`}
                    sx={{ position: 'relative', display: 'block', width: '100%', p: 0, overflow: 'hidden' }}>
          <Box component="img" src={img.url} alt={img.originalName}
               loading={priority && index === 0 ? 'eager' : 'lazy'}
               fetchPriority={priority && index === 0 ? 'high' : undefined}
               decoding="async"
               sx={{ display: 'block', width: '100%', objectFit: 'cover',
                     height: shown.length === 1 ? 'auto' : 240, maxHeight: 520 }} />
          {extra > 0 && index === shown.length - 1 && (
            <Box aria-hidden="true" sx={{ position: 'absolute', inset: 0, bgcolor: 'overlay.main', color: 'common.white',
                       display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 32 }}>
              +{extra}
            </Box>
          )}
        </ButtonBase>
      ))}

      <Dialog open={Boolean(viewing)} onClose={() => setViewIndex(null)} fullWidth maxWidth="xl"
              aria-label="Xem ảnh bài viết">
        {viewing && (
          <Box sx={{ display: 'flex', flexDirection: { xs: 'column', md: 'row' }, height: { md: '90dvh' } }}>
            <Box sx={{ flex: 1, position: 'relative', bgcolor: 'common.black', display: 'flex',
                       alignItems: 'center', justifyContent: 'center', minHeight: 0 }}>
              <Box component="img" src={viewing.url} alt={viewing.originalName}
                   sx={{ display: 'block', maxWidth: '100%', maxHeight: { xs: '60dvh', md: '90dvh' },
                         objectFit: 'contain' }} />

              {viewIndex > 0 && (
                <IconButton aria-label="Ảnh trước" onClick={() => setViewIndex(viewIndex - 1)}
                            sx={{ ...ARROW_SX, left: 8 }}>
                  <ChevronLeft size={22} />
                </IconButton>
              )}
              {viewIndex < images.length - 1 && (
                <IconButton aria-label="Ảnh sau" onClick={() => setViewIndex(viewIndex + 1)}
                            sx={{ ...ARROW_SX, right: 8 }}>
                  <ChevronRight size={22} />
                </IconButton>
              )}
              {images.length > 1 && (
                <Typography variant="caption"
                            sx={{ position: 'absolute', bottom: 8, left: '50%', transform: 'translateX(-50%)',
                                  color: 'common.white', bgcolor: 'overlay.main', px: 1.5, py: 0.25, borderRadius: 3 }}>
                  {viewIndex + 1} / {images.length}
                </Typography>
              )}
            </Box>
            <PostInfoPanel post={post} onClose={() => setViewIndex(null)} />
          </Box>
        )}
      </Dialog>
    </Box>
  );
}

function PostInfoPanel({ post, onClose }) {
  return (
    <Box sx={{ width: { xs: 'auto', md: 360 }, flexShrink: 0, overflowY: 'auto', p: 2 }}>
      <Stack direction="row" sx={{ justifyContent: 'flex-end' }}>
        <IconButton size="small" aria-label="Đóng" onClick={onClose}><X size={18} /></IconButton>
      </Stack>

      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 2 }}>
        <AuthorAvatar author={post.author} anonymous={post.anonymous} />
        <Box>
          <AuthorLink author={post.author} anonymous={post.anonymous} sx={{ fontWeight: 600 }} />
          <Typography variant="body2" color="text.secondary">
            {formatRelative(post.createdAt)} ·{' '}
            {post.group
              ? (post.group.privacy === 'PUBLIC' ? 'Nhóm công khai' : 'Nhóm riêng tư')
              : POST_VISIBILITY[post.visibility]}
            {post.updatedAt && ' · đã chỉnh sửa'}
          </Typography>
        </Box>
      </Stack>

      <PostBadges post={post} />
      <RichText text={post.content} />

      {post.tags.length > 0 && (
        <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 0.5, mt: 1 }}>
          {post.tags.map((t) => <Chip key={t.id} size="small" label={`#${t.name}`} />)}
        </Stack>
      )}

      <Divider sx={{ my: 2 }} />
      <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>Bình luận</Typography>
      <Box sx={{ mx: -2 }}>
        <CommentSection post={post} />
      </Box>
    </Box>
  );
}

function PostDocuments({ documents }) {
  const [error, setError] = useState('');
  const [downloadingId, setDownloadingId] = useState(null);
  if (documents.length === 0) return null;

  const handleDownload = async (doc) => {
    if (downloadingId === doc.id) return;
    setError('');
    setDownloadingId(doc.id);
    try {
      await fileApi.download(doc.id, doc.originalName);
    } catch (err) {
      setError(await getBlobErrorMessage(err, 'Không thể tải tệp, vui lòng thử lại'));
    } finally {
      setDownloadingId(null);
    }
  };

  return (
    <Box sx={{ px: 2, pb: 1 }}>
      <Stack spacing={1} sx={{ pt: 0.5 }}>
        {documents.map((doc) => (
          <Stack key={doc.id} direction="row" spacing={1.5}
                 sx={{ alignItems: 'center', p: 1, pr: 1.5, border: 1, borderColor: 'divider', borderRadius: 2.5,
                       bgcolor: 'surface.muted' }}>
            <Box sx={{ width: 40, height: 40, borderRadius: 2, flexShrink: 0, display: 'grid', placeItems: 'center',
                       bgcolor: 'surface.sage', color: 'primary.dark' }}>
              <FileText size={20} />
            </Box>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Typography variant="body2" noWrap sx={{ fontWeight: 600, color: 'secondary.main' }}>
                {doc.originalName}
              </Typography>
              <Typography variant="caption" color="text.secondary">{formatSize(doc.size)}</Typography>
            </Box>
            <Stack direction="row" sx={{ flexShrink: 0 }}>
              <PdfPreviewButton fileId={doc.id} name={doc.originalName} />
              <Button size="small" startIcon={<Download size={16} />}
                      disabled={downloadingId === doc.id} onClick={() => handleDownload(doc)}>
                {downloadingId === doc.id ? 'Đang tải...' : 'Tải xuống'}
              </Button>
            </Stack>
          </Stack>
        ))}
      </Stack>
      {error && <Alert severity="error" sx={{ mt: 1 }}>{error}</Alert>}
    </Box>
  );
}
