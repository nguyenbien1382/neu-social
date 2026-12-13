import { lazy, useState } from 'react';
import {
  Avatar, Box, ButtonBase, Dialog, IconButton, Link, Menu, MenuItem, Paper, Popover, Stack, Tooltip, Typography,
} from '@mui/material';
import { Link as RouterLink } from 'react-router-dom';
import { Check, CheckCheck, EllipsisVertical, Forward, Pin, Plus, Reply, SmilePlus, X } from 'lucide-react';
import { stripMarkup } from '../../utils/richText';
import { fileApi } from '../../api/fileApi';
import { getBlobErrorMessage } from '../../utils/errors';
import { useMessageAction } from '../../hooks/useChat';
import EmojiPicker from '../post/EmojiPicker';
import ConfirmDialog from '../ui/ConfirmDialog';
import LoadOnOpen from '../ui/LoadOnOpen';

const ReportDialog = lazy(() => import('../report/ReportDialog'));

const QUICK_REACTIONS = ['👍', '❤️', '😆', '😮', '😢', '😡'];

/** "Đã gửi", "Đã xem", or the little avatars of who has read it in a group */
function SeenLine({ seen }) {
  if (seen === 'sent' || seen === 'seen') {
    return (
      <Typography variant="caption" color="text.secondary" sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
        {seen === 'seen' ? <><CheckCheck size={14} /> Đã xem</> : <><Check size={14} /> Đã gửi</>}
      </Typography>
    );
  }
  const names = seen.map((u) => u.fullName).join(', ');
  return (
    <Tooltip title={`Đã xem: ${names}`}>
      <Stack direction="row" spacing={-0.5} sx={{ mt: 0.25 }}>
        <Box component="span" className="visually-hidden">Đã xem bởi {names}</Box>
        {seen.slice(0, 5).map((u) => (
          <Avatar key={u.id} aria-hidden="true" src={u.avatarUrl || undefined}
                  sx={{ width: 16, height: 16, fontSize: 9, border: 1, borderColor: 'background.paper' }}>
            {u.fullName?.[0]}
          </Avatar>
        ))}
        {seen.length > 5 && <Typography variant="caption" color="text.secondary" aria-hidden="true" sx={{ pl: 1 }}>+{seen.length - 5}</Typography>}
      </Stack>
    </Tooltip>
  );
}

const time = (value) =>
  new Date(value).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit' });

/**
 * seen: for my newest message, who has read it: null (nothing to show), 'sent' (nobody yet),
 * 'seen' (direct chat), or an array of users (group chat).
 */
export default function MessageBubble({
  message, showSender, conversationId, onReply, onForward, onEdit, seen, touch,
}) {
  const { mine, sender, type, content, file, post } = message;
  // A message hidden by an admin is as empty as a recalled one: no content, no actions on it
  const hidden = Boolean(message.hiddenByAdmin);
  const recalled = message.recalled || hidden;
  const canEdit = mine && type === 'TEXT' && !recalled;
  const action = useMessageAction(conversationId);

  const [downloadError, setDownloadError] = useState('');
  const [downloading, setDownloading] = useState(false);
  const [actionError, setActionError] = useState('');
  const [viewing, setViewing] = useState(false);
  const [reactAnchor, setReactAnchor] = useState(null);
  const [pickerAnchor, setPickerAnchor] = useState(null);
  const [menuAnchor, setMenuAnchor] = useState(null);
  const [reporting, setReporting] = useState(false);
  const [confirm, setConfirm] = useState(null);            // 'recall' | 'hide' | null

  const isImage = !recalled && type === 'FILE' && file?.fileType === 'IMAGE';
  const reactions = message.reactions ?? [];
  const myReaction = reactions.find((r) => r.mine)?.emoji;
  const bubbleColors = mine
    ? { bgcolor: 'primary.dark', color: 'common.white' }
    : { bgcolor: 'background.paper', color: 'text.primary', border: 1, borderColor: 'divider' };
  const hasMenu = !hidden;
  const actionsOpen = Boolean(reactAnchor || pickerAnchor || menuAnchor);

  const run = (name, extra = {}) => {
    setActionError('');
    action.mutate({ action: name, messageId: message.id, ...extra }, {
      onError: (e) => setActionError(e?.response?.data?.message ?? 'Không thể thực hiện thao tác'),
    });
  };

  // One reaction per person: choosing your current emoji again removes it, another one replaces it
  const react = (emoji) => {
    setReactAnchor(null);
    setPickerAnchor(null);
    if (emoji === myReaction) run('unreact');
    else run('react', { emoji });
  };

  const closeMenuThen = (fn) => () => {
    setMenuAnchor(null);
    fn();
  };

  // On touch screens "react" lives in the ⋮ menu: open the reaction bar from the same button
  const reactFromMenu = () => {
    const button = menuAnchor;
    setMenuAnchor(null);
    setReactAnchor(button);
  };

  // The download endpoint needs the Bearer token, so fetch it with Axios instead of a plain link
  const download = async () => {
    if (downloading) return;
    setDownloadError('');
    setDownloading(true);
    try {
      await fileApi.download(file.id, file.originalName);
    } catch (err) {
      setDownloadError(await getBlobErrorMessage(err, 'Không thể tải tệp'));
    } finally {
      setDownloading(false);
    }
  };

  // ---------- the message itself ----------
  let body;
  if (recalled) {
    body = (
      <Paper variant="outlined" sx={{ px: 1.5, py: 0.75, borderRadius: 4, bgcolor: 'transparent' }}>
        <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
          {hidden ? 'Tin nhắn đã bị quản trị viên ẩn'
            : mine ? 'Bạn đã thu hồi một tin nhắn' : 'Tin nhắn đã bị thu hồi'}
        </Typography>
      </Paper>
    );
  } else {
    body = (
      <Box sx={{ display: 'flex', flexDirection: 'column', alignItems: mine ? 'flex-end' : 'flex-start', minWidth: 0 }}>
        {/* A picture is shown on its own, without a bubble; click to see it full size */}
        {isImage && (
          <ButtonBase component="button" type="button" aria-label={`Xem ảnh ${file.originalName}`}
                      onClick={() => setViewing(true)}
                      sx={{ display: 'block', maxWidth: '100%', borderRadius: 2, overflow: 'hidden', cursor: 'zoom-in' }}>
            <Box component="img" src={file.url} alt={file.originalName} loading="lazy" decoding="async"
                 sx={{ display: 'block', maxWidth: '100%', maxHeight: 280 }} />
          </ButtonBase>
        )}

        {type === 'FILE' && file && !isImage && (
          <Paper elevation={0} sx={{ px: 1.5, py: 0.75, borderRadius: 4, ...bubbleColors }}>
            <Link component="button" type="button" color="inherit" underline="always"
                  disabled={downloading} onClick={download}
                  sx={{ textAlign: 'left', wordBreak: 'break-all', opacity: downloading ? 0.6 : 1 }}>
              {file.originalName}
            </Link>
          </Paper>
        )}

        {type === 'POST' && (
          post ? (
            <Paper variant="outlined" component={RouterLink} to={`/posts/${post.id}`}
                   sx={{ p: 1, display: 'block', textDecoration: 'none', color: 'text.primary', borderRadius: 2 }}>
              <Typography variant="subtitle2">{post.author.fullName}</Typography>
              <Typography variant="body2" sx={{ display: '-webkit-box', WebkitLineClamp: 3,
                                                 WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
                {stripMarkup(post.content) || 'Xem bài viết'}
              </Typography>
            </Paper>
          ) : (
            <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
              Bài viết không còn khả dụng
            </Typography>
          )
        )}

        {content && (
          <Paper elevation={0} sx={{ px: 1.5, py: 0.75, borderRadius: 4, mt: type === 'TEXT' ? 0 : 0.5, ...bubbleColors }}>
            <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'break-word' }}>
              {content}
            </Typography>
          </Paper>
        )}
      </Box>
    );
  }

  // ---------- react, reply, ⋮ ----------
  // Mouse: all three appear on hover (or when a button has keyboard focus).
  // Touch: only ⋮ is shown, always; react and reply are inside its menu, so the bubble keeps its width.
  const actions = ((!recalled && !touch) || hasMenu) ? (
    <Stack direction={mine ? 'row-reverse' : 'row'} className="msg-actions"
           sx={{ alignItems: 'center', opacity: actionsOpen || touch ? 1 : 0, transition: 'opacity 0.15s',
                 flexShrink: 0 }}>
      {!recalled && !touch && (
        <Tooltip title="Bày tỏ cảm xúc">
          <IconButton size="small" aria-label="Bày tỏ cảm xúc" onClick={(e) => setReactAnchor(e.currentTarget)}>
            <SmilePlus size={17} />
          </IconButton>
        </Tooltip>
      )}
      {!recalled && !touch && (
        <Tooltip title="Trả lời">
          <IconButton size="small" aria-label="Trả lời" onClick={() => onReply(message)}>
            <Reply size={17} />
          </IconButton>
        </Tooltip>
      )}
      {hasMenu && (
        <Tooltip title="Xem thêm">
          <IconButton size="small" aria-label="Tùy chọn tin nhắn" onClick={(e) => setMenuAnchor(e.currentTarget)}>
            <EllipsisVertical size={17} />
          </IconButton>
        </Tooltip>
      )}
    </Stack>
  ) : null;

  return (
    // The id lets a search result scroll to this message (jumpToMessage)
    <Box id={`msg-${message.id}`}
         sx={{ display: 'flex', gap: 1, justifyContent: mine ? 'flex-end' : 'flex-start', mb: 1, borderRadius: 2,
               '&:hover .msg-actions, &:focus-within .msg-actions': { opacity: 1 } }}>
      {!mine && <Avatar src={sender.avatarUrl || undefined} sx={{ width: 32, height: 32 }}>{sender.fullName?.[0]}</Avatar>}

      {/* Column that only grows as wide as its content, up to 75% of the chat */}
      <Box sx={{ maxWidth: '75%', minWidth: 0, display: 'flex', flexDirection: 'column',
                 alignItems: mine ? 'flex-end' : 'flex-start' }}>
        {!mine && showSender && (
          <Typography variant="caption" color="text.secondary">{sender.fullName}</Typography>
        )}
        {message.forwarded && !recalled && (
          <Typography variant="caption" color="text.secondary" sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
            <Forward size={14} /> Đã chuyển tiếp
          </Typography>
        )}

        {/* The quoted message this one answers */}
        {message.replyTo && (
          <Box sx={{ borderLeft: 3, borderColor: 'divider', pl: 1, mb: 0.25, maxWidth: '100%' }}>
            <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
              Trả lời {message.replyTo.senderName}
            </Typography>
            {/* For a recalled or hidden message the server's text already says so ("đã thu hồi" / "đã ẩn") */}
            <Typography variant="caption" color="text.secondary" noWrap
                        sx={{ display: 'block', fontStyle: message.replyTo.recalled ? 'italic' : 'normal' }}>
              {message.replyTo.text}
            </Typography>
          </Box>
        )}

        {/* The message, with the hover buttons on the side facing the middle of the chat */}
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.5, flexDirection: mine ? 'row-reverse' : 'row',
                   maxWidth: '100%' }}>
          {body}
          {actions}
        </Box>

        {reactions.length > 0 && (
          <Stack direction="row" spacing={0.5} sx={{ mt: -0.5, zIndex: 1 }}>
            {reactions.map((r) => (
              <ButtonBase key={r.emoji} onClick={() => react(r.emoji)}
                          aria-pressed={Boolean(r.mine)}
                          aria-label={`${r.mine ? 'Bỏ' : 'Thả'} cảm xúc ${r.emoji} (${r.count})`}
                          sx={{ px: 0.75, py: 0.125, borderRadius: 3, fontSize: 13, bgcolor: r.mine ? 'surface.sage' : 'background.paper',
                                border: 1, borderColor: r.mine ? 'primary.main' : 'divider' }}>
                {r.emoji}{r.count > 1 && <Box component="span" sx={{ ml: 0.25 }}>{r.count}</Box>}
              </ButtonBase>
            ))}
          </Stack>
        )}

        {(downloadError || actionError) && (
          <Typography variant="caption" color="error">{downloadError || actionError}</Typography>
        )}
        {seen && <SeenLine seen={seen} />}
        <Typography variant="caption" color="text.secondary" sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
          {message.pinned && <Pin size={13} />}
          {time(message.createdAt)}
          {message.edited && !recalled && ' · đã chỉnh sửa'}
          {!mine && !recalled && (
            <>
              {' · '}
              <Link component="button" type="button" variant="caption" color="inherit" underline="hover"
                    onClick={() => setReporting(true)}>
                Báo cáo
              </Link>
            </>
          )}
        </Typography>
      </Box>

      {/* Quick reactions, plus "+" for the full emoji list */}
      <Popover open={Boolean(reactAnchor)} anchorEl={reactAnchor} onClose={() => setReactAnchor(null)}
               anchorOrigin={{ vertical: 'top', horizontal: 'center' }}
               transformOrigin={{ vertical: 'bottom', horizontal: 'center' }}
               slotProps={{ paper: { sx: { borderRadius: 6 } } }}>
        <Stack direction="row" sx={{ p: 0.5 }}>
          {QUICK_REACTIONS.map((emoji) => (
            <ButtonBase key={emoji} onClick={() => react(emoji)}
                        aria-label={`Bày tỏ cảm xúc ${emoji}`}
                        aria-pressed={emoji === myReaction}
                        sx={{ fontSize: 22, width: 36, height: 36, borderRadius: '50%',
                              bgcolor: emoji === myReaction ? 'action.selected' : 'transparent',
                              '&:hover': { bgcolor: 'action.hover' } }}>
              {emoji}
            </ButtonBase>
          ))}
          <IconButton size="small" aria-label="Chọn biểu tượng cảm xúc khác"
                      onClick={() => { const anchor = reactAnchor; setReactAnchor(null); setPickerAnchor(anchor); }}>
            <Plus size={18} />
          </IconButton>
        </Stack>
      </Popover>
      <EmojiPicker anchorEl={pickerAnchor} onClose={() => setPickerAnchor(null)} onPick={react} />

      {/* ⋮ menu: recall, pin, forward */}
      <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}>
        {touch && !recalled && <MenuItem onClick={reactFromMenu}>Bày tỏ cảm xúc</MenuItem>}
        {touch && !recalled && <MenuItem onClick={closeMenuThen(() => onReply(message))}>Trả lời</MenuItem>}
        {canEdit && <MenuItem onClick={closeMenuThen(() => onEdit(message))}>Chỉnh sửa</MenuItem>}
        {!recalled && (
          <MenuItem onClick={closeMenuThen(() => run(message.pinned ? 'unpin' : 'pin'))}>
            {message.pinned ? 'Bỏ ghim' : 'Ghim tin nhắn'}
          </MenuItem>
        )}
        {!recalled && (
          <MenuItem onClick={closeMenuThen(() => onForward(message))}>Chuyển tiếp</MenuItem>
        )}
        {mine && !recalled && (
          <MenuItem onClick={closeMenuThen(() => setConfirm('recall'))}>Thu hồi với mọi người</MenuItem>
        )}
        {!hidden && <MenuItem onClick={closeMenuThen(() => setConfirm('hide'))}>Thu hồi với bạn</MenuItem>}
      </Menu>

      <ConfirmDialog open={Boolean(confirm)} danger
                     title={confirm === 'recall' ? 'Thu hồi với mọi người?' : 'Thu hồi với bạn?'}
                     text={confirm === 'recall'
                       ? 'Tin nhắn này sẽ bị thu hồi với mọi người trong cuộc trò chuyện.'
                       : 'Tin nhắn sẽ bị ẩn với bạn, những người khác vẫn thấy.'}
                     confirmLabel="Thu hồi"
                     onConfirm={() => { run(confirm); setConfirm(null); }}
                     onClose={() => setConfirm(null)} />

      {!mine && (
        <LoadOnOpen open={reporting}>
          <ReportDialog open={reporting} onClose={() => setReporting(false)}
                        targetType="MESSAGE" targetId={message.id} />
        </LoadOnOpen>
      )}

      {isImage && (
        <Dialog open={viewing} onClose={() => setViewing(false)} maxWidth="lg"
                aria-label={`Xem ảnh ${file.originalName}`}>
          <Box sx={{ position: 'relative', bgcolor: 'common.black' }}>
            <IconButton aria-label="Đóng" onClick={() => setViewing(false)}
                        sx={{ position: 'absolute', top: 8, right: 8, zIndex: 1, color: 'common.white',
                              bgcolor: 'overlay.main', '&:hover': { bgcolor: 'overlay.strong' } }}>
              <X size={20} />
            </IconButton>
            <Box component="img" src={file.url} alt={file.originalName}
                 sx={{ display: 'block', maxWidth: '100%', maxHeight: '90dvh', objectFit: 'contain' }} />
          </Box>
        </Dialog>
      )}
    </Box>
  );
}
