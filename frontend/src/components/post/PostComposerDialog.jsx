import { useMemo, useRef, useState, useEffect } from 'react';
import {
  Alert, Autocomplete, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle,
  FormControlLabel, IconButton, LinearProgress, MenuItem, Stack, Switch, TextField, ToggleButton, ToggleButtonGroup, Typography,
} from '@mui/material';
import { FileText, ImagePlus, Paperclip, X } from 'lucide-react';
import { fileApi } from '../../api/fileApi';
import { useCourses, useCreatePost, useTags, useUpdatePost } from '../../hooks/usePosts';
import { getErrorMessage } from '../../utils/errors';
import { formatSize, POST_VISIBILITY } from '../../utils/format';
import { makeThumbnail } from '../../utils/image';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const DOC_EXT = ['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'zip'];
const MAX_IMAGE = 5 * 1024 * 1024;
const MAX_DOC = 50 * 1024 * 1024;
const MAX_FILES = 10;
const MAX_TAGS = 5;

export default function PostComposerDialog({ open, onClose, post, groupId, initialType = 'NORMAL' }) {
  if (!open) return null;
  return (
    <ComposerBody key={post?.id ?? 'new'} onClose={onClose} post={post} groupId={groupId}
                  initialType={initialType} />
  );
}

function ComposerBody({ onClose, post, groupId, initialType }) {
  const isEdit = Boolean(post);
  const inGroup = Boolean(groupId ?? post?.group);
  const { data: tags = [] } = useTags();
  const { data: courses = [] } = useCourses();
  const createPost = useCreatePost();
  const updatePost = useUpdatePost();

  const initialForm = useMemo(() => ({
    content: post?.content ?? '',
    postType: post?.postType ?? initialType,
    visibility: post?.visibility ?? 'PUBLIC',
    courseId: post?.course?.id ?? null,
    tagIds: post?.tags.map((t) => t.id) ?? [],
    anonymous: post?.anonymous ?? false,     // chosen when creating; the backend ignores it on edit
  }), [post, initialType]);

  const [form, setForm] = useState(initialForm);
  // Each item is either an attachment the post already has, or a new local file
  const [items, setItems] = useState(() =>
    (post?.attachments ?? []).map((a) => ({ key: `existing-${a.id}`, existing: a })));
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [upload, setUpload] = useState(null);   // { percent, current, count } while files are uploading
  const [confirmClose, setConfirmClose] = useState(false);

  const uploadedRef = useRef(new Map());   // item key -> file id, so a retry doesn't upload twice
  const itemsRef = useRef(items);
  useEffect(() => { itemsRef.current = items; });
  useEffect(() => () => itemsRef.current.forEach((i) => i.preview && URL.revokeObjectURL(i.preview)), []);

  const isDirty =
    JSON.stringify(form) !== JSON.stringify(initialForm) ||
    items.some((i) => i.file) ||
    items.length !== (post?.attachments.length ?? 0);

  const hasContent = form.content.trim().length > 0;
  const canSubmit =
    !submitting &&
    (hasContent || items.length > 0) &&
    (form.postType !== 'QUESTION' || hasContent) &&
    (!isEdit || isDirty);

  const set = (name, value) => setForm((f) => ({ ...f, [name]: value }));

  const addFiles = (fileList) => {
    setError('');
    const accepted = [];
    for (const file of fileList) {
      const ext = file.name.split('.').pop().toLowerCase();
      const isImage = IMAGE_TYPES.includes(file.type);
      if (!isImage && !DOC_EXT.includes(ext)) {
        setError(`"${file.name}": định dạng không được hỗ trợ`);
        continue;
      }
      if (file.size > (isImage ? MAX_IMAGE : MAX_DOC)) {
        setError(`"${file.name}" vượt quá ${isImage ? 5 : 50} MB`);
        continue;
      }
      accepted.push({ key: crypto.randomUUID(), file, isImage, preview: null });
    }
    if (items.length + accepted.length > MAX_FILES) {
      setError(`Tối đa ${MAX_FILES} tệp cho mỗi bài viết`);
    }
    const kept = accepted.slice(0, MAX_FILES - items.length);
    setItems((cur) => [...cur, ...kept]);
    kept.filter((i) => i.isImage).forEach(attachThumbnail);
  };

  // Thumbnails are built in the background; the item shows a grey box until its thumbnail is ready
  const attachThumbnail = async (item) => {
    try {
      const url = await makeThumbnail(item.file);
      if (!itemsRef.current.some((i) => i.key === item.key)) {
        URL.revokeObjectURL(url);          // removed before the thumbnail was ready
        return;
      }
      setItems((cur) => cur.map((i) => (i.key === item.key ? { ...i, preview: url } : i)));
    } catch {
      // no preview: the grey box stays, the upload itself is unaffected
    }
  };

  const removeItem = (key) => {
    setItems((cur) => {
      const item = cur.find((i) => i.key === key);
      if (item?.preview) URL.revokeObjectURL(item.preview);
      return cur.filter((i) => i.key !== key);
    });
  };

  const handleSubmit = async () => {
    setError('');
    setSubmitting(true);
    try {
      // 1. Upload new files one by one (keeps their order), reusing uploads from a failed attempt
      const pending = items.filter((i) => i.file && !uploadedRef.current.has(i.key));
      const totalBytes = pending.reduce((sum, i) => sum + i.file.size, 0) || 1;
      let doneBytes = 0;
      if (pending.length > 0) setUpload({ percent: 0, current: 1, count: pending.length });

      const fileIds = [];
      for (const item of items) {
        if (item.existing) {
          fileIds.push(item.existing.id);
        } else {
          if (!uploadedRef.current.has(item.key)) {
            const current = pending.indexOf(item) + 1;
            const uploaded = await fileApi.upload(item.file, (p) => {
              const loaded = doneBytes + (item.file.size * p) / 100;
              const percent = Math.round((loaded / totalBytes) * 100);
              setUpload((u) => (u?.percent === percent && u.current === current
                ? u : { percent, current, count: pending.length }));
            });
            doneBytes += item.file.size;
            uploadedRef.current.set(item.key, uploaded.id);
          }
          fileIds.push(uploadedRef.current.get(item.key));
        }
      }
      setUpload(null);
      // 2. Create or update the post with the file IDs
      const body = { ...form, fileIds };
      if (isEdit) await updatePost.mutateAsync({ id: post.id, body });
      else await createPost.mutateAsync({ groupId, body });
      onClose();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setUpload(null);
      setSubmitting(false);
    }
  };

  const requestClose = () => {
    if (submitting) return;
    if (isDirty) setConfirmClose(true);
    else onClose();
  };

  const images = items.filter((i) => (i.existing ? i.existing.fileType === 'IMAGE' : i.isImage));
  const documents = items.filter((i) => (i.existing ? i.existing.fileType === 'DOCUMENT' : !i.isImage));

  return (
    <>
      <Dialog open onClose={requestClose} fullWidth maxWidth="sm">
        <DialogTitle>{isEdit ? 'Chỉnh sửa bài viết' : 'Tạo bài viết'}</DialogTitle>
        <DialogContent dividers>
          {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

          <ToggleButtonGroup exclusive size="small" value={form.postType} sx={{ mb: 2 }}
                             onChange={(_, v) => v && set('postType', v)}>
            <ToggleButton value="NORMAL">Bài viết</ToggleButton>
            <ToggleButton value="QUESTION">Câu hỏi</ToggleButton>
          </ToggleButtonGroup>

          <TextField fullWidth multiline minRows={4} autoFocus
                     placeholder={form.postType === 'QUESTION' ? 'Bạn muốn hỏi điều gì?' : 'Bạn đang nghĩ gì?'}
                     value={form.content} onChange={(e) => set('content', e.target.value)}
                     inputProps={{ maxLength: 10000 }} />

          {images.length > 0 && (
            <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 1, mt: 2 }}>
              {images.map((i) => (
                <Box key={i.key} sx={{ position: 'relative' }}>
                  {i.preview ?? i.existing?.url ? (
                    <Box component="img" src={i.preview ?? i.existing.url} alt="" decoding="async"
                         sx={{ width: '100%', aspectRatio: '1', objectFit: 'cover', borderRadius: 1 }} />
                  ) : (
                    <Box sx={{ width: '100%', aspectRatio: '1', borderRadius: 1, bgcolor: 'action.hover' }} />
                  )}
                  <IconButton size="small" aria-label="Bỏ ảnh" onClick={() => removeItem(i.key)}
                              sx={{ position: 'absolute', top: 4, right: 4, p: 0.5, bgcolor: 'background.paper', boxShadow: 1,
                                    '&:hover': { bgcolor: 'background.paper' } }}>
                    <X size={16} />
                  </IconButton>
                </Box>
              ))}
            </Box>
          )}

          {documents.length > 0 && (
            <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 1, mt: 2 }}>
              {documents.map((i) => {
                const name = i.existing?.originalName ?? i.file.name;
                const size = i.existing?.size ?? i.file.size;
                return (
                  <Chip key={i.key} icon={<FileText size={16} />} label={`${name} (${formatSize(size)})`}
                        onDelete={() => removeItem(i.key)} />
                );
              })}
            </Stack>
          )}

          <Stack direction="row" spacing={1} useFlexGap sx={{ mt: 2, flexWrap: 'wrap' }}>
            <Button variant="outlined" size="small" component="label" disabled={items.length >= MAX_FILES}
                    startIcon={<ImagePlus size={16} />}>
              Thêm ảnh
              <input hidden multiple type="file" accept={IMAGE_TYPES.join(',')}
                     onChange={(e) => { addFiles(e.target.files); e.target.value = ''; }} />
            </Button>
            <Button variant="outlined" size="small" component="label" disabled={items.length >= MAX_FILES}
                    startIcon={<Paperclip size={16} />}>
              Thêm tài liệu
              <input hidden multiple type="file" accept={DOC_EXT.map((x) => `.${x}`).join(',')}
                     onChange={(e) => { addFiles(e.target.files); e.target.value = ''; }} />
            </Button>
            <Typography variant="caption" color="text.secondary" sx={{ alignSelf: 'center' }}>
              {items.length}/{MAX_FILES} tệp
            </Typography>
          </Stack>

          <Autocomplete sx={{ mt: 2 }} options={courses}
                        getOptionLabel={(c) => `${c.code} - ${c.name}`}
                        value={courses.find((c) => c.id === form.courseId) ?? null}
                        onChange={(_, c) => set('courseId', c?.id ?? null)}
                        renderInput={(params) => <TextField {...params} label="Học phần (không bắt buộc)" />} />

          <Autocomplete multiple sx={{ mt: 2 }} options={tags} getOptionLabel={(t) => t.name}
                        value={tags.filter((t) => form.tagIds.includes(t.id))}
                        onChange={(_, list) => set('tagIds', list.map((t) => t.id))}
                        getOptionDisabled={(t) => form.tagIds.length >= MAX_TAGS && !form.tagIds.includes(t.id)}
                        renderInput={(params) => <TextField {...params} label={`Thẻ chủ đề (tối đa ${MAX_TAGS})`} />} />

          {inGroup ? (
            <>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
                Bài viết trong nhóm hiển thị với những người xem được nội dung nhóm.
              </Typography>
              {!isEdit && (
                <>
                  <FormControlLabel sx={{ mt: 1 }}
                                    control={<Switch checked={form.anonymous}
                                                     onChange={(e) => set('anonymous', e.target.checked)} />}
                                    label="Đăng ẩn danh" />
                  <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
                    Tên và ảnh đại diện của bạn sẽ không hiển thị trên bài viết. Không thể đổi sau khi đăng.
                  </Typography>
                </>
              )}
            </>
          ) : (
            <TextField select fullWidth sx={{ mt: 2 }} label="Ai có thể xem"
                       value={form.visibility} onChange={(e) => set('visibility', e.target.value)}>
              {Object.entries(POST_VISIBILITY).map(([value, label]) => (
                <MenuItem key={value} value={value}>{label}</MenuItem>
              ))}
            </TextField>
          )}
        </DialogContent>

        {submitting && (
          <Box sx={{ px: 3, py: 1.5 }}>
            <Typography variant="caption" color="text.secondary">
              {upload
                ? `Đang tải lên tệp ${upload.current}/${upload.count}... ${upload.percent}%`
                : 'Đang lưu bài viết...'}
            </Typography>
            <LinearProgress variant={upload ? 'determinate' : 'indeterminate'}
                            value={upload?.percent ?? 0} sx={{ mt: 0.5 }} />
          </Box>
        )}

        <DialogActions>
          <Button onClick={requestClose} disabled={submitting}>Hủy</Button>
          <Button variant="contained" onClick={handleSubmit} disabled={!canSubmit}>
            {submitting ? 'Đang lưu...' : isEdit ? 'Lưu thay đổi' : 'Đăng'}
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={confirmClose} onClose={() => setConfirmClose(false)}>
        <DialogTitle>{isEdit ? 'Bỏ các thay đổi?' : 'Bỏ bài viết này?'}</DialogTitle>
        <DialogContent>Nội dung chưa lưu sẽ bị mất.</DialogContent>
        <DialogActions>
          <Button onClick={() => setConfirmClose(false)}>Tiếp tục soạn</Button>
          <Button color="error" onClick={onClose}>Bỏ</Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
