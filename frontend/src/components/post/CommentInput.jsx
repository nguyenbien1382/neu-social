import { useEffect, useRef, useState } from 'react';
import {
  Box, Button, Checkbox, FormControlLabel, IconButton, Stack, TextField, Tooltip, Typography,
} from '@mui/material';
import InsertEmoticonOutlinedIcon from '@mui/icons-material/InsertEmoticonOutlined';
import AddPhotoAlternateOutlinedIcon from '@mui/icons-material/AddPhotoAlternateOutlined';
import CloseIcon from '@mui/icons-material/Close';
import { fileApi } from '../../api/fileApi';
import { getErrorMessage } from '../../utils/errors';
import { makeThumbnail } from '../../utils/image';
import EmojiPicker from './EmojiPicker';

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const MAX_IMAGE = 5 * 1024 * 1024;

/**
 * Used for new comments, replies and edits. onSubmit({ content, anonymous, imageFileId }) may throw to show an error.
 * allowImage: offer the picture button (new comments only, an edit keeps the existing picture).
 * allowEmpty: an empty text is fine, e.g. editing a comment that has a picture.
 */
export default function CommentInput({
  onSubmit, onCancel, initialValue = '', placeholder = 'Viết bình luận...',
  submitLabel = 'Gửi', autoFocus = false, canBeAnonymous = false,
  allowImage = true, allowEmpty = false,
}) {
  const [value, setValue] = useState(initialValue);
  const [anonymous, setAnonymous] = useState(false);
  const [image, setImage] = useState(null);                // { file, preview }
  const [emojiAnchor, setEmojiAnchor] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const inputRef = useRef(null);
  const uploadedIdRef = useRef(null);                      // so a retry after a failed send doesn't upload again

  // Free the preview when it changes or the box goes away
  useEffect(() => () => image && URL.revokeObjectURL(image.preview), [image]);

  const canSend = (value.trim() || image || allowEmpty) && !busy;

  const clearImage = () => {
    uploadedIdRef.current = null;
    setImage(null);
  };

  const pickImage = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!IMAGE_TYPES.includes(file.type)) return setError('Chỉ chấp nhận ảnh JPG, PNG, GIF hoặc WEBP');
    if (file.size > MAX_IMAGE) return setError('Ảnh tối đa 5 MB');
    setError('');
    uploadedIdRef.current = null;
    try {
      setImage({ file, preview: await makeThumbnail(file) });
    } catch {
      setError('Không đọc được ảnh này, hãy thử ảnh khác');
    }
  };

  // Insert at the cursor, then put the cursor right after the emoji
  const insertEmoji = (emoji) => {
    const el = inputRef.current;
    const start = el?.selectionStart ?? value.length;
    const end = el?.selectionEnd ?? value.length;
    setValue(value.slice(0, start) + emoji + value.slice(end));
    setEmojiAnchor(null);
    requestAnimationFrame(() => {
      el?.focus();
      const pos = start + emoji.length;
      el?.setSelectionRange(pos, pos);
    });
  };

  const submit = async () => {
    if (!canSend) return;
    setBusy(true);
    setError('');
    try {
      if (image && uploadedIdRef.current === null) {
        uploadedIdRef.current = (await fileApi.upload(image.file)).id;
      }
      await onSubmit({
        content: value.trim(),
        anonymous: canBeAnonymous && anonymous,
        imageFileId: uploadedIdRef.current,
      });
      setValue('');
      clearImage();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const handleKeyDown = (e) => {
    // isComposing: don't send while a Vietnamese input method is still composing a letter
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      submit();
    }
    if (e.key === 'Escape' && onCancel) {
      e.stopPropagation();          // inside the image viewer, Esc shouldn't close the viewer too
      onCancel();
    }
  };

  return (
    <Box>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'flex-end' }}>
        <TextField fullWidth size="small" multiline maxRows={6} autoFocus={autoFocus}
                   placeholder={placeholder} value={value} disabled={busy} inputRef={inputRef}
                   onChange={(e) => setValue(e.target.value)} onKeyDown={handleKeyDown}
                   slotProps={{ htmlInput: { maxLength: 2000 } }}
                   onFocus={(e) => {   // put the cursor at the end (useful for "@Tên " and edits)
                     const len = e.target.value.length;
                     e.target.setSelectionRange(len, len);
                   }} />
        <Button variant="contained" onClick={submit} disabled={!canSend}>{submitLabel}</Button>
        {onCancel && <Button onClick={onCancel} disabled={busy}>Hủy</Button>}
      </Stack>

      {image && (
        <Box sx={{ position: 'relative', display: 'inline-block', mt: 1 }}>
          <Box component="img" src={image.preview} alt=""
               sx={{ display: 'block', maxHeight: 96, maxWidth: 160, borderRadius: 1 }} />
          <IconButton size="small" aria-label="Bỏ ảnh" disabled={busy} onClick={clearImage}
                      sx={{ position: 'absolute', top: 2, right: 2, bgcolor: 'background.paper' }}>
            <CloseIcon fontSize="small" />
          </IconButton>
        </Box>
      )}

      <Stack direction="row" sx={{ alignItems: 'center', mt: 0.5 }}>
        <Tooltip title="Biểu tượng cảm xúc">
          <span>
            <IconButton size="small" disabled={busy} onClick={(e) => setEmojiAnchor(e.currentTarget)}>
              <InsertEmoticonOutlinedIcon fontSize="small" />
            </IconButton>
          </span>
        </Tooltip>
        {allowImage && (
          <Tooltip title="Đính kèm ảnh">
            <span>
              <IconButton size="small" component="label" disabled={busy}>
                <AddPhotoAlternateOutlinedIcon fontSize="small" />
                <input hidden type="file" accept={IMAGE_TYPES.join(',')} onChange={pickImage} />
              </IconButton>
            </span>
          </Tooltip>
        )}
        {canBeAnonymous && (
          <FormControlLabel sx={{ ml: 1 }}
                            control={<Checkbox size="small" checked={anonymous} disabled={busy}
                                               onChange={(e) => setAnonymous(e.target.checked)} />}
                            label={<Typography variant="caption">Bình luận ẩn danh</Typography>} />
        )}
      </Stack>
      <EmojiPicker anchorEl={emojiAnchor} onClose={() => setEmojiAnchor(null)} onPick={insertEmoji} />

      {error && <Typography variant="caption" color="error">{error}</Typography>}
    </Box>
  );
}
