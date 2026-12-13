import { useEffect, useId, useState } from 'react';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import {
  Avatar, Box, Button, ClickAwayListener, IconButton, InputBase, List, ListItem, ListItemAvatar,
  ListItemButton, ListItemIcon, ListItemText, ListSubheader, Paper, Typography,
} from '@mui/material';
import { History, Search, X } from 'lucide-react';
import { useDebounce } from '../../hooks/useDebounce';
import {
  MIN_LENGTH, useDeleteHistory, useSaveKeyword, useSearchHistory, useSuggest,
} from '../../hooks/useSearch';

export default function SearchBox() {
  const popupId = useId();
  const navigate = useNavigate();
  const location = useLocation();
  const [params] = useSearchParams();
  const [text, setText] = useState('');
  const [open, setOpen] = useState(false);

  const debounced = useDebounce(text.trim(), 300);
  const typing = text.trim().length >= MIN_LENGTH;

  const history = useSearchHistory(open && !typing);
  const suggest = useSuggest(debounced, open && typing);
  const saveKeyword = useSaveKeyword();
  const removeHistory = useDeleteHistory();

  // On the results page, the box shows the keyword being searched
  const urlKeyword = location.pathname === '/search' ? params.get('q') ?? '' : null;
  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (urlKeyword !== null) setText(urlKeyword);
  }, [urlKeyword]);

  // UC07: confirm a search = save the keyword, then show results
  const submit = (keyword) => {
    const q = keyword.trim();
    if (q.length < MIN_LENGTH) return;
    setOpen(false);
    setText(q);
    saveKeyword.mutate(q);
    navigate(`/search?q=${encodeURIComponent(q)}`);
  };

  // UC07: a suggested user or group opens directly, without a search
  const go = (path) => {
    setOpen(false);
    navigate(path);
  };

  const items = history.data ?? [];
  const data = suggest.data;

  return (
    <ClickAwayListener onClickAway={() => setOpen(false)}>
      <Box component="search" onKeyDown={(e) => { if (e.key === 'Escape') setOpen(false); }} sx={{
        position: 'relative', display: 'flex', alignItems: 'center', flex: 1, minWidth: 0, maxWidth: 440,
        minHeight: 40, px: 1.5, borderRadius: 20, border: 1.5,
        color: 'text.secondary',
        // Resting: a quiet tinted pill. Open: white with the teal focus ring, like every other input
        bgcolor: open ? 'background.paper' : 'action.hover',
        borderColor: open ? 'primary.main' : 'transparent',
        boxShadow: (theme) => (open ? `0 0 0 3px ${theme.palette.action.focus}` : 'none'),
        '@media (forced-colors: active)': open ? { outline: '2px solid Highlight', outlineOffset: 2 } : {},
        transition: 'background-color 160ms, border-color 160ms, box-shadow 160ms',
      }}>
        <Search size={18} />
        <InputBase
          type="search"
          placeholder="Tìm bạn bè, nhóm, bài viết..."
          value={text}
          inputProps={{
            role: 'combobox',
            'aria-label': 'Tìm kiếm',
            'aria-expanded': open,
            'aria-controls': open ? popupId : undefined,
            'aria-autocomplete': 'list',
            enterKeyHint: 'search',
            autoCorrect: 'off',
            autoCapitalize: 'none',
            spellCheck: false,
          }}
          sx={{ color: 'text.primary', ml: 1, flex: 1, minWidth: 0, fontSize: '0.9375rem' }}
          onFocus={() => setOpen(true)}
          onChange={(e) => { setText(e.target.value); setOpen(true); }}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              e.preventDefault();
              if (e.nativeEvent.isComposing || e.keyCode === 229) return;
              submit(text);
            }
          }}
        />

        {open && (
          <Paper id={popupId} elevation={8} sx={{
            position: 'absolute', top: '100%', left: 0, right: 0, mt: 1, p: 0.75,
            minWidth: { xs: 'min(calc(100dvw - 24px), 320px)', sm: 0 },
            maxHeight: 440, overflowY: 'auto', zIndex: 1, borderRadius: 3, border: 1, borderColor: 'divider',
            color: 'text.primary',
            '& .MuiListItemButton-root': { borderRadius: 2 },
          }}>
            {!typing ? (
              // ---------- recent searches ----------
              <List dense
                    subheader={
                      <ListSubheader sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                        Tìm kiếm gần đây
                        {items.length > 0 && (
                          <Button size="small" onClick={() => removeHistory.mutate(null)}>Xóa tất cả</Button>
                        )}
                      </ListSubheader>
                    }>
                {items.length === 0 && !history.isLoading && (
                  <Typography color="text.secondary" variant="body2" sx={{ px: 2, pb: 1 }}>
                    Chưa có lịch sử tìm kiếm
                  </Typography>
                )}
                {items.map((h) => (
                  <ListItem key={h.id} disablePadding
                            secondaryAction={
                              <IconButton edge="end" size="small" aria-label="Xóa"
                                          onClick={() => removeHistory.mutate(h.id)}>
                                <X size={16} />
                              </IconButton>
                            }>
                    <ListItemButton onClick={() => submit(h.keyword)}>
                      <ListItemIcon sx={{ minWidth: 34, color: 'text.secondary' }}><History size={18} /></ListItemIcon>
                      <ListItemText primary={h.keyword} />
                    </ListItemButton>
                  </ListItem>
                ))}
              </List>
            ) : (
              // ---------- live suggestions ----------
              <List dense>
                {data?.keywords?.map((k) => (
                  <ListItemButton key={`k-${k}`} onClick={() => submit(k)}>
                    <ListItemIcon sx={{ minWidth: 34, color: 'text.secondary' }}><History size={18} /></ListItemIcon>
                    <ListItemText primary={k} />
                  </ListItemButton>
                ))}

                {data?.users?.length > 0 && <ListSubheader>Người dùng</ListSubheader>}
                {data?.users?.map((u) => (
                  <ListItemButton key={`u-${u.id}`} onClick={() => go(`/users/${u.id}`)}>
                    <ListItemAvatar sx={{ minWidth: 44 }}>
                      <Avatar src={u.avatarUrl ?? undefined} sx={{ width: 32, height: 32 }}>{u.fullName?.[0]}</Avatar>
                    </ListItemAvatar>
                    <ListItemText primary={u.fullName} />
                  </ListItemButton>
                ))}

                {data?.groups?.length > 0 && <ListSubheader>Nhóm</ListSubheader>}
                {data?.groups?.map((g) => (
                  <ListItemButton key={`g-${g.id}`} onClick={() => go(`/groups/${g.id}`)}>
                    <ListItemAvatar sx={{ minWidth: 44 }}>
                      <Avatar variant="rounded" src={g.avatarUrl ?? undefined} sx={{ width: 32, height: 32 }}>
                        {g.name?.[0]}
                      </Avatar>
                    </ListItemAvatar>
                    <ListItemText primary={g.name}
                                  secondary={g.privacy === 'PUBLIC' ? 'Nhóm công khai' : 'Nhóm riêng tư'} />
                  </ListItemButton>
                ))}

                <ListItemButton onClick={() => submit(text)}>
                  <ListItemIcon sx={{ minWidth: 34, color: 'text.secondary' }}><Search size={18} /></ListItemIcon>
                  <ListItemText primary={`Tìm kiếm "${text.trim()}"`} />
                </ListItemButton>
              </List>
            )}
          </Paper>
        )}
      </Box>
    </ClickAwayListener>
  );
}
