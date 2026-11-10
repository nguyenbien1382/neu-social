import { useState } from 'react';
import {
  Avatar, Box, ButtonBase, Dialog, IconButton, Link, Menu, MenuItem, Paper, Popover, Stack, Tooltip, Typography,
} from '@mui/material';
import { Link as RouterLink } from 'react-router-dom';
import AddReactionOutlinedIcon from '@mui/icons-material/AddReactionOutlined';
import ReplyIcon from '@mui/icons-material/Reply';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import PushPinIcon from '@mui/icons-material/PushPin';
import ShortcutIcon from '@mui/icons-material/Shortcut';
import AddIcon from '@mui/icons-material/Add';
import { fileApi } from '../../api/fileApi';
import { useMessageAction } from '../../hooks/useChat';
import EmojiPicker from '../post/EmojiPicker';

const QUICK_REACTIONS = ['👍', '❤️', '😆', '😮', '😢', '😡'];

const time = (value) =>
  new Date(value).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit' });

export default function MessageBubble({ message, showSender, conversationId, onReply, onForward }) {
  const { mine, sender, type, content, file, post, recalled } = message;
  const action = useMessageAction(conversationId);

  const [downloadError, setDownloadError] = useState('');
  const [viewing, setViewing] = useState(false);
  const [reactAnchor, setReactAnchor] = useState(null);
  const [pickerAnchor, setPickerAnchor] = useState(null);
  const [menuAnchor, setMenuAnchor] = useState(null);

  const isImage = !recalled && type === 'FILE' && file?.fileType === 'IMAGE';
  const reactions = message.reactions ?? [];
  const myReaction = reactions.find((r) => r.mine)?.emoji;
  const bubbleColors = { bgcolor: mine ? 'primary.main' : 'grey.100', color: mine ? 'primary.contrastText' : 'text.primary' };
  const actionsOpen = Boolean(reactAnchor || pickerAnchor || menuAnchor);

  const run = (name, extra = {}) => action.mutate({ action: name, messageId: message.id, ...extra });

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

  // The download endpoint needs the Bearer token, so fetch it with Axios instead of a plain link
  const download = () => {
    setDownloadError('');
    fileApi.download(file.id, file.originalName).catch(() => setDownloadError('Không thể tải tệp'));
  };

  // ---------- the message itself ----------
  let body;
  if (recalled) {
    body = (
      <Paper variant="outlined" sx={{ px: 1.5, py: 0.75, borderRadius: 4, bgcolor: 'transparent' }}>
        <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
          {mine ? 'Bạn đã thu hồi một tin nhắn' : 'Tin nhắn đã bị thu hồi'}
        </Typography>
      </Paper>
    );
  } else {
    body = (
      <Box sx={{ display: 'flex', flexDirection: 'column', alignItems: mine ? 'flex-end' : 'flex-start', minWidth: 0 }}>
        {/* A picture is shown on its own, without a bubble; click to see it full size */}
        {isImage && (
          <Box component="img" src={file.url} alt={file.originalName} loading="lazy" decoding="async"
               onClick={() => setViewing(true)}
               sx={{ display: 'block', maxWidth: '100%', maxHeight: 280, borderRadius: 2, cursor: 'zoom-in' }} />
        )}

        {type === 'FILE' && file && !isImage && (
          <Paper elevation={0} sx={{ px: 1.5, py: 0.75, borderRadius: 4, ...bubbleColors }}>
            <Link component="button" type="button" color="inherit" underline="always" onClick={download}
                  sx={{ textAlign: 'left', wordBreak: 'break-all' }}>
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
                {post.content || 'Xem bài viết'}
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
            <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
              {content}
            </Typography>
          </Paper>
        )}
      </Box>
    );
  }

  // ---------- buttons shown on hover: react, reply, ⋮ ----------
  const actions = (
    <Stack direction={mine ? 'row-reverse' : 'row'} className="msg-actions"
           sx={{ alignItems: 'center', opacity: actionsOpen ? 1 : 0, transition: 'opacity 0.15s', flexShrink: 0 }}>
      {!recalled && (
        <Tooltip title="Bày tỏ cảm xúc">
          <IconButton size="small" onClick={(e) => setReactAnchor(e.currentTarget)}>
            <AddReactionOutlinedIcon fontSize="small" />
          </IconButton>
        </Tooltip>
      )}
      {!recalled && (
        <Tooltip title="Trả lời">
          <IconButton size="small" onClick={() => onReply(message)}>
            <ReplyIcon fontSize="small" />
          </IconButton>
        </Tooltip>
      )}
      <Tooltip title="Xem thêm">
        <IconButton size="small" onClick={(e) => setMenuAnchor(e.currentTarget)}>
          <MoreVertIcon fontSize="small" />
        </IconButton>
      </Tooltip>
    </Stack>
  );

  return (
    <Box sx={{ display: 'flex', gap: 1, justifyContent: mine ? 'flex-end' : 'flex-start', mb: 1,
               '&:hover .msg-actions': { opacity: 1 } }}>
      {!mine && <Avatar src={sender.avatarUrl || undefined} sx={{ width: 32, height: 32 }}>{sender.fullName?.[0]}</Avatar>}

      {/* Column that only grows as wide as its content, up to 75% of the chat */}
      <Box sx={{ maxWidth: '75%', minWidth: 0, display: 'flex', flexDirection: 'column',
                 alignItems: mine ? 'flex-end' : 'flex-start' }}>
        {!mine && showSender && (
          <Typography variant="caption" color="text.secondary">{sender.fullName}</Typography>
        )}
        {message.forwarded && !recalled && (
          <Typography variant="caption" color="text.secondary" sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
            <ShortcutIcon sx={{ fontSize: 14 }} /> Đã chuyển tiếp
          </Typography>
        )}

        {/* The quoted message this one answers */}
        {message.replyTo && (
          <Box sx={{ borderLeft: 3, borderColor: 'divider', pl: 1, mb: 0.25, maxWidth: '100%' }}>
            <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
              Trả lời {message.replyTo.senderName}
            </Typography>
            <Typography variant="caption" color="text.secondary" noWrap
                        sx={{ display: 'block', fontStyle: message.replyTo.recalled ? 'italic' : 'normal' }}>
              {message.replyTo.recalled ? 'Tin nhắn đã bị thu hồi' : message.replyTo.text}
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
                          sx={{ px: 0.75, borderRadius: 3, fontSize: 13, bgcolor: 'background.paper',
                                border: 1, borderColor: r.mine ? 'primary.main' : 'divider' }}>
                {r.emoji}{r.count > 1 && <Box component="span" sx={{ ml: 0.25 }}>{r.count}</Box>}
              </ButtonBase>
            ))}
          </Stack>
        )}

        {downloadError && <Typography variant="caption" color="error">{downloadError}</Typography>}
        <Typography variant="caption" color="text.secondary" sx={{ display: 'flex', alignItems: 'center', gap: 0.5 }}>
          {message.pinned && <PushPinIcon sx={{ fontSize: 13 }} />}
          {time(message.createdAt)}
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
                        sx={{ fontSize: 22, width: 36, height: 36, borderRadius: '50%',
                              bgcolor: emoji === myReaction ? 'action.selected' : 'transparent',
                              '&:hover': { bgcolor: 'action.hover' } }}>
              {emoji}
            </ButtonBase>
          ))}
          <IconButton size="small" onClick={(e) => { setPickerAnchor(e.currentTarget); setReactAnchor(null); }}>
            <AddIcon fontSize="small" />
          </IconButton>
        </Stack>
      </Popover>
      <EmojiPicker anchorEl={pickerAnchor} onClose={() => setPickerAnchor(null)} onPick={react} />

      {/* ⋮ menu: recall, pin, forward */}
      <Menu anchorEl={menuAnchor} open={Boolean(menuAnchor)} onClose={() => setMenuAnchor(null)}>
        {mine && !recalled && (
          <MenuItem onClick={closeMenuThen(() => {
            if (window.confirm('Thu hồi tin nhắn này với mọi người?')) run('recall');
          })}>
            Thu hồi với mọi người
          </MenuItem>
        )}
        <MenuItem onClick={closeMenuThen(() => {
          if (window.confirm('Tin nhắn sẽ bị ẩn với bạn, những người khác vẫn thấy. Tiếp tục?')) run('hide');
        })}>
          Thu hồi với bạn
        </MenuItem>
        {!recalled && (
          <MenuItem onClick={closeMenuThen(() => run(message.pinned ? 'unpin' : 'pin'))}>
            {message.pinned ? 'Bỏ ghim' : 'Ghim tin nhắn'}
          </MenuItem>
        )}
        {!recalled && (
          <MenuItem onClick={closeMenuThen(() => onForward(message))}>Chuyển tiếp</MenuItem>
        )}
      </Menu>

      {isImage && (
        <Dialog open={viewing} onClose={() => setViewing(false)} maxWidth="lg">
          <Box component="img" src={file.url} alt={file.originalName} onClick={() => setViewing(false)}
               sx={{ display: 'block', maxWidth: '100%', maxHeight: '90vh', objectFit: 'contain' }} />
        </Dialog>
      )}
    </Box>
  );
}
