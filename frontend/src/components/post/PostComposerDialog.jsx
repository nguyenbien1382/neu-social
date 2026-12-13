import { useMemo, useRef, useState, useEffect } from 'react';
import {
  Alert, Autocomplete, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle,
  FormControlLabel, IconButton, LinearProgress, MenuItem, Stack, Switch, TextField, ToggleButton, ToggleButtonGroup, Typography,
} from '@mui/material';
import { ChartNoAxesColumn, FileText, ImagePlus, Paperclip, Plus, Trash2, X } from 'lucide-react';
import { fileApi } from '../../api/fileApi';
import { useCourses, useCreatePost, useTags, useUpdatePost } from '../../hooks/usePosts';
import { useMentionText } from '../../hooks/useMentionText';
import { getErrorMessage } from '../../utils/errors';
import { formatSize, POST_VISIBILITY } from '../../utils/format';
import { makeThumbnail } from '../../utils/image';
import { toEditable } from '../../utils/richText';
import { toLocalDateTime } from '../../utils/time';
import MentionField from '../ui/MentionField';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const DOC_EXT = ['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'zip'];
const MAX_IMAGE = 5 * 1024 * 1024;
const MAX_DOC = 50 * 1024 * 1024;
const MAX_FILES = 10;
const MAX_TAGS = 5;

// ---------- poll (backend: 2-10 options, closesAt between 5 minutes and 365 days ahead, or none) ----------
const MIN_OPTIONS = 2;
const MAX_OPTIONS = 10;
let uidSeq = 0;
const uid = () => globalThis.crypto?.randomUUID?.() ?? `id-${Date.now()}-${++uidSeq}`;
const makePoll = () => ({
  options: [{ id: uid(), text: '' }, { id: uid(), text: '' }],
  multipleChoice: false,
  duration: 'NONE',
  customAt: '',
});
const DURATIONS = [['NONE', 'Không giới hạn'], ['1', '1 ngày'], ['3', '3 ngày'], ['7', '1 tuần'], ['CUSTOM', 'Chọn thời điểm...']];
const DAY = 24 * 60 * 60 * 1000;

function closesAtOf(poll) {
  if (poll.duration === 'NONE') return null;
  if (poll.duration === 'CUSTOM') return poll.customAt ? new Date(poll.customAt) : undefined;
  return new Date(Date.now() + Number(poll.duration) * DAY);
}

/** What is wrong with the poll, or null when it can be sent */
function pollError(poll) {
  const options = poll.options.map((o) => o.text.trim());
  if (options.filter(Boolean).length < MIN_OPTIONS) return `Cần ít nhất ${MIN_OPTIONS} phương án`;
  if (options.some((o) => !o)) return 'Hãy điền hoặc xóa các phương án còn trống';
  if (new Set(options.map((o) => o.toLowerCase())).size !== options.length) return 'Các phương án không được trùng nhau';
  const closesAt = closesAtOf(poll);
  if (closesAt === undefined) return 'Hãy chọn thời điểm kết thúc';
  if (closesAt) {
    const ahead = closesAt.getTime() - Date.now();
    if (Number.isNaN(ahead) || ahead < 5 * 60 * 1000) return 'Thời điểm kết thúc phải sau ít nhất 5 phút';
    if (ahead > 365 * DAY) return 'Thời điểm kết thúc tối đa là 1 năm';
  }
  return null;
}

const pollBody = (poll) => {
  const closesAt = closesAtOf(poll);
  return {
    options: poll.options.map((o) => o.text.trim()),
    multipleChoice: poll.multipleChoice,             // always sent: the backend rejects a missing boolean
    closesAt: closesAt ? toLocalDateTime(closesAt) : null,
  };
};

function PollEditor({ poll, onChange, problem, needsText, onRemove, disabled }) {
  const setOption = (id, text) =>
    onChange({ ...poll, options: poll.options.map((o) => (o.id === id ? { ...o, text } : o)) });
  const removeOption = (id) =>
    onChange({ ...poll, options: poll.options.filter((o) => o.id !== id) });

  return (
    <Box sx={{ mt: 2, p: 1.5, border: 1, borderColor: 'divider', borderRadius: 3, bgcolor: 'surface.muted' }}>
      <Stack direction="row" sx={{ alignItems: 'center', mb: 1 }}>
        <Typography variant="subtitle2" sx={{ flex: 1 }}>Bình chọn</Typography>
        <Button size="small" color="inherit" sx={{ color: 'text.secondary' }} disabled={disabled} onClick={onRemove}>
          Bỏ bình chọn
        </Button>
      </Stack>
      <Stack spacing={1}>
        {poll.options.map((o, i) => (
          <Stack key={o.id} direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
            <TextField fullWidth size="small" placeholder={`Phương án ${i + 1}`} value={o.text}
                       disabled={disabled}
                       onChange={(e) => setOption(o.id, e.target.value)}
                       slotProps={{ htmlInput: { maxLength: 200, 'aria-label': `Phương án ${i + 1}` } }}
                       sx={{ bgcolor: 'background.paper' }} />
            <IconButton size="small" aria-label={`Xóa phương án ${i + 1}`}
                        disabled={disabled || poll.options.length <= MIN_OPTIONS}
                        onClick={() => removeOption(o.id)}>
              <Trash2 size={16} />
            </IconButton>
          </Stack>
        ))}
      </Stack>
      <Button size="small" startIcon={<Plus size={16} />} sx={{ mt: 1 }}
              disabled={disabled || poll.options.length >= MAX_OPTIONS}
              onClick={() => onChange({ ...poll, options: [...poll.options, { id: uid(), text: '' }] })}>
        Thêm phương án ({poll.options.length}/{MAX_OPTIONS})
      </Button>

      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} sx={{ mt: 1.5, alignItems: { sm: 'center' } }}>
        <FormControlLabel sx={{ flex: 1 }} label="Cho phép chọn nhiều phương án"
                          control={<Switch checked={poll.multipleChoice} disabled={disabled}
                                           onChange={(e) => onChange({ ...poll, multipleChoice: e.target.checked })} />} />
        <TextField select size="small" label="Kết thúc sau" value={poll.duration} disabled={disabled} sx={{ minWidth: 170 }}
                   onChange={(e) => onChange({ ...poll, duration: e.target.value })}>
          {DURATIONS.map(([value, label]) => <MenuItem key={value} value={value}>{label}</MenuItem>)}
        </TextField>
      </Stack>
      {poll.duration === 'CUSTOM' && (
        <TextField type="datetime-local" size="small" label="Thời điểm kết thúc" value={poll.customAt}
                   disabled={disabled}
                   onChange={(e) => onChange({ ...poll, customAt: e.target.value })}
                   slotProps={{ inputLabel: { shrink: true } }} sx={{ mt: 1.5, bgcolor: 'background.paper' }} />
      )}
      {(problem || needsText) && (
        <Typography variant="caption" color="warning.main" component="p" sx={{ mt: 1 }}>
          {problem ?? 'Hãy viết câu hỏi cho cuộc bình chọn vào ô nội dung phía trên'}
        </Typography>
      )}
      <Typography variant="caption" color="text.secondary" component="p" sx={{ mt: 0.5 }}>
        Không thể sửa bình chọn sau khi đăng.
      </Typography>
    </Box>
  );
}

/** initialType / initialCourseId preset a new post, e.g. a question from a course page. */
export default function PostComposerDialog({
  open, onClose, post, groupId, initialType = 'NORMAL', initialCourseId = null,
}) {
  if (!open) return null;
  return (
    <ComposerBody key={post?.id ?? 'new'} onClose={onClose} post={post} groupId={groupId}
                  initialType={initialType} initialCourseId={initialCourseId} />
  );
}

function ComposerBody({ onClose, post, groupId, initialType, initialCourseId }) {
  const isEdit = Boolean(post);
  const inGroup = Boolean(groupId ?? post?.group);
  const { data: tags = [] } = useTags();
  const { data: courses = [] } = useCourses();
  const createPost = useCreatePost();
  const updatePost = useUpdatePost();

  // The text box shows mentions as "@Name"; markup() turns them back into "@[Name](id)" on submit
  const text = useMentionText(post?.content ?? '');
  const initialText = useMemo(() => toEditable(post?.content ?? '').plain, [post]);
  const [poll, setPoll] = useState(null);       // null = no poll; only offered when creating

  const initialForm = useMemo(() => ({
    postType: post?.postType ?? initialType,
    visibility: post?.visibility ?? 'PUBLIC',
    courseId: post ? (post.course?.id ?? null) : initialCourseId,
    tagIds: post?.tags?.map((t) => t.id) ?? [],
    anonymous: post?.anonymous ?? false,     // chosen when creating; the backend ignores it on edit
  }), [post, initialType, initialCourseId]);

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
  const removedKeysRef = useRef(new Set());
  const mountedRef = useRef(true);
  useEffect(() => { itemsRef.current = items; });
  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      itemsRef.current.forEach((i) => i.preview && URL.revokeObjectURL(i.preview));
    };
  }, []);

  const isDirty =
    text.value !== initialText ||
    JSON.stringify(form) !== JSON.stringify(initialForm) ||
    items.some((i) => i.file) ||
    items.length !== (post?.attachments?.length ?? 0) ||
    poll !== null;

  const hasContent = text.value.trim().length > 0;
  const pollProblem = poll && pollError(poll);
  const canSubmit =
    !submitting &&
    (hasContent || items.length > 0) &&
    (form.postType !== 'QUESTION' || hasContent) &&
    (!poll || (hasContent && !pollProblem)) &&      // a poll needs a question to go with it
    (!post?.poll || hasContent) &&                  // an existing poll still needs question text
    (!isEdit || isDirty);

  const set = (name, value) => setForm((f) => ({ ...f, [name]: value }));

  const addFiles = (fileList) => {
    setError('');
    const accepted = [];
    for (const file of fileList) {
      const ext = file.name.includes('.') ? file.name.split('.').pop().toLowerCase() : '';
      const isImage = IMAGE_TYPES.includes(file.type);
      if (!isImage && !DOC_EXT.includes(ext)) {
        setError(`"${file.name}": định dạng không được hỗ trợ`);
        continue;
      }
      if (file.size > (isImage ? MAX_IMAGE : MAX_DOC)) {
        setError(`"${file.name}" vượt quá ${isImage ? 5 : 50} MB`);
        continue;
      }
      accepted.push({ key: uid(), file, isImage, preview: null });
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
      if (!mountedRef.current || removedKeysRef.current.has(item.key)) {
        URL.revokeObjectURL(url);          // unmounted or removed before the thumbnail was ready
        return;
      }
      setItems((cur) => cur.map((i) => (i.key === item.key ? { ...i, preview: url } : i)));
    } catch {
      // no preview: the grey box stays, the upload itself is unaffected
    }
  };

  const removeItem = (key) => {
    removedKeysRef.current.add(key);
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
      const body = {
        ...form,
        content: text.markup(),
        fileIds,
        ...(!isEdit && poll && { poll: pollBody(poll) }),
      };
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

          <ToggleButtonGroup exclusive size="small" value={form.postType} disabled={submitting} sx={{ mb: 2 }}
                             onChange={(_, v) => v && set('postType', v)}>
            <ToggleButton value="NORMAL">Bài viết</ToggleButton>
            <ToggleButton value="QUESTION">Câu hỏi</ToggleButton>
          </ToggleButtonGroup>

          <MentionField mention={text} fullWidth multiline minRows={4} autoFocus disabled={submitting}
                        placeholder={(poll || post?.poll) ? 'Đặt câu hỏi cho cuộc bình chọn...'
                          : form.postType === 'QUESTION' ? 'Bạn muốn hỏi điều gì?' : 'Bạn đang nghĩ gì?'}
                        helperText="Gõ @ để nhắc đến bạn bè, # để gắn hashtag"
                        slotProps={{ htmlInput: { maxLength: 10000 } }} />

          {poll && <PollEditor poll={poll} onChange={setPoll} problem={pollProblem} disabled={submitting}
                               needsText={!hasContent} onRemove={() => setPoll(null)} />}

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
                  <IconButton size="small" aria-label="Bỏ ảnh" disabled={submitting} onClick={() => removeItem(i.key)}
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
                        onDelete={submitting ? undefined : () => removeItem(i.key)} />
                );
              })}
            </Stack>
          )}

          <Stack direction="row" spacing={1} useFlexGap sx={{ mt: 2, flexWrap: 'wrap' }}>
            <Button variant="outlined" size="small" component="label" disabled={submitting || items.length >= MAX_FILES}
                    startIcon={<ImagePlus size={16} />}>
              Thêm ảnh
              <input hidden multiple type="file" accept={IMAGE_TYPES.join(',')} disabled={submitting}
                     onChange={(e) => { addFiles(e.target.files); e.target.value = ''; }} />
            </Button>
            <Button variant="outlined" size="small" component="label" disabled={submitting || items.length >= MAX_FILES}
                    startIcon={<Paperclip size={16} />}>
              Thêm tài liệu
              <input hidden multiple type="file" accept={DOC_EXT.map((x) => `.${x}`).join(',')} disabled={submitting}
                     onChange={(e) => { addFiles(e.target.files); e.target.value = ''; }} />
            </Button>
            {!isEdit && !poll && (
              <Button variant="outlined" size="small" startIcon={<ChartNoAxesColumn size={16} />}
                      disabled={submitting} onClick={() => setPoll(makePoll())}>
                Thêm bình chọn
              </Button>
            )}
            <Typography variant="caption" color="text.secondary" sx={{ alignSelf: 'center' }}>
              {items.length}/{MAX_FILES} tệp
            </Typography>
          </Stack>

          <Autocomplete sx={{ mt: 2 }} options={courses} disabled={submitting}
                        getOptionLabel={(c) => `${c.code} - ${c.name}`}
                        value={courses.find((c) => c.id === form.courseId) ?? null}
                        onChange={(_, c) => set('courseId', c?.id ?? null)}
                        renderInput={(params) => <TextField {...params} label="Học phần (không bắt buộc)" />} />

          <Autocomplete multiple sx={{ mt: 2 }} options={tags} disabled={submitting} getOptionLabel={(t) => t.name}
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
                                    control={<Switch checked={form.anonymous} disabled={submitting}
                                                     onChange={(e) => set('anonymous', e.target.checked)} />}
                                    label="Đăng ẩn danh" />
                  <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
                    Tên và ảnh đại diện của bạn sẽ không hiển thị trên bài viết. Không thể đổi sau khi đăng.
                  </Typography>
                </>
              )}
            </>
          ) : (
            <TextField select fullWidth sx={{ mt: 2 }} label="Ai có thể xem" disabled={submitting}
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
