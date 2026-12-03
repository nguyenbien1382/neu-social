import { useState } from 'react';
import {
  Alert, Box, Button, ButtonBase, Stack, Typography,
} from '@mui/material';
import { Check, ChartNoAxesColumn } from 'lucide-react';
import { useVotePoll } from '../../hooks/usePosts';
import { getErrorMessage } from '../../utils/errors';

const when = (value) =>
  new Date(value).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', year: 'numeric' });

/**
 * A post's poll. Before voting (or while changing a vote) the options can be picked; after voting, or
 * once the poll is closed, each option shows its share of the voters as a bar.
 */
export default function PostPoll({ post }) {
  const { poll } = post;
  const vote = useVotePoll();
  const myChoices = poll.options.filter((o) => o.votedByMe).map((o) => o.id);
  const [changing, setChanging] = useState(false);
  const [picked, setPicked] = useState([]);

  const choosing = !poll.closed && (!poll.votedByMe || changing);
  const send = (optionIds) =>
    vote.mutate({ postId: post.id, optionIds }, { onSuccess: () => { setChanging(false); setPicked([]); } });

  const toggle = (id) => {
    if (!poll.multipleChoice) {
      send([id]);                                   // one choice: picking it is the vote
      return;
    }
    setPicked((cur) => (cur.includes(id) ? cur.filter((x) => x !== id) : [...cur, id]));
  };

  const startChange = () => {
    setPicked(myChoices);
    setChanging(true);
  };

  return (
    <Box sx={{ mx: 2, mb: 1.5, p: 1.5, border: 1, borderColor: 'divider', borderRadius: 3, bgcolor: 'surface.muted' }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 1, color: 'text.secondary' }}>
        <ChartNoAxesColumn size={16} />
        <Typography variant="caption" sx={{ fontWeight: 600 }}>
          {poll.multipleChoice ? 'Bình chọn · chọn được nhiều phương án' : 'Bình chọn · chọn một phương án'}
        </Typography>
      </Stack>

      <Stack spacing={0.75} role={choosing ? (poll.multipleChoice ? 'group' : 'radiogroup') : undefined}
             aria-label={choosing ? 'Các phương án' : undefined}>
        {poll.options.map((o) => {
          if (choosing) {
            const checked = picked.includes(o.id);
            return (
              <ButtonBase key={o.id} disabled={vote.isPending} onClick={() => toggle(o.id)}
                          role={poll.multipleChoice ? 'checkbox' : 'radio'} aria-checked={checked}
                          sx={{ justifyContent: 'flex-start', gap: 1.25, px: 1.5, borderRadius: 2, border: 1,
                                borderColor: checked ? 'primary.main' : 'divider', bgcolor: 'background.paper',
                                textAlign: 'left', '&:hover': { borderColor: 'primary.light' } }}>
                <Box aria-hidden sx={{ width: 18, height: 18, flexShrink: 0, display: 'grid', placeItems: 'center',
                                       borderRadius: poll.multipleChoice ? 1 : '50%', border: 2,
                                       borderColor: checked ? 'primary.main' : 'text.disabled',
                                       bgcolor: checked && poll.multipleChoice ? 'primary.main' : 'transparent',
                                       color: 'common.white' }}>
                  {checked && (poll.multipleChoice
                    ? <Check size={13} strokeWidth={2.5} />
                    : <Box sx={{ width: 8, height: 8, borderRadius: '50%', bgcolor: 'primary.main' }} />)}
                </Box>
                <Typography variant="body2" sx={{ py: 1, overflowWrap: 'anywhere' }}>{o.text}</Typography>
              </ButtonBase>
            );
          }
          const share = poll.totalVoters > 0 ? Math.round((o.votes / poll.totalVoters) * 100) : 0;
          return (
            <Box key={o.id} sx={{ position: 'relative', borderRadius: 2, overflow: 'hidden', bgcolor: 'background.paper',
                                  border: 1, borderColor: o.votedByMe ? 'primary.main' : 'divider' }}>
              <Box aria-hidden sx={{ position: 'absolute', inset: 0, width: `${share}%`, bgcolor: 'surface.sage',
                                     transition: 'width 300ms' }} />
              <Stack direction="row" spacing={1} sx={{ position: 'relative', px: 1.5, py: 1, alignItems: 'center' }}>
                {o.votedByMe && <Box component="span" sx={{ display: 'inline-flex', color: 'primary.dark' }}><Check size={16} /></Box>}
                <Typography variant="body2" sx={{ flex: 1, minWidth: 0, overflowWrap: 'anywhere',
                                                   fontWeight: o.votedByMe ? 600 : 400 }}>
                  {o.text}
                </Typography>
                <Typography variant="body2" sx={{ fontWeight: 600, fontVariantNumeric: 'tabular-nums' }}>
                  {share}%
                </Typography>
                <Typography variant="caption" color="text.secondary" sx={{ minWidth: 48, textAlign: 'right' }}>
                  {o.votes} phiếu
                </Typography>
              </Stack>
            </Box>
          );
        })}
      </Stack>

      {vote.isError && <Alert severity="error" sx={{ mt: 1 }}>{getErrorMessage(vote.error)}</Alert>}

      <Stack direction="row" spacing={1} useFlexGap sx={{ mt: 1, alignItems: 'center', flexWrap: 'wrap' }}>
        <Typography variant="caption" color="text.secondary" sx={{ flex: 1, minWidth: 160 }}>
          {poll.totalVoters} người đã bình chọn
          {poll.closed ? ' · Đã kết thúc' : poll.closesAt ? ` · Kết thúc lúc ${when(poll.closesAt)}` : ''}
        </Typography>
        {choosing && poll.multipleChoice && (
          <Button size="small" variant="contained" disabled={picked.length === 0 || vote.isPending}
                  onClick={() => send(picked)}>
            Bình chọn
          </Button>
        )}
        {changing && (
          <Button size="small" onClick={() => setChanging(false)} disabled={vote.isPending}>Hủy</Button>
        )}
        {!poll.closed && poll.votedByMe && !changing && (
          <>
            <Button size="small" onClick={startChange}>Đổi lựa chọn</Button>
            <Button size="small" color="inherit" sx={{ color: 'text.secondary' }} disabled={vote.isPending}
                    onClick={() => send([])}>
              Rút lại
            </Button>
          </>
        )}
      </Stack>
    </Box>
  );
}
