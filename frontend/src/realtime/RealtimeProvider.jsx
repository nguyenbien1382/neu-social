import { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { useQueryClient } from '@tanstack/react-query';
import api from '../api/axios';
import { tokenStorage } from '../utils/tokenStorage';
import { useAuth } from '../context/AuthContext';

const TYPING_MS = 4000;          // how long "X đang nhập..." stays after the last TYPING event

// Two contexts on purpose: typing changes several times a second while someone types, and only the open
// chat cares. Keeping it apart from `connected` means the layout, the bell and the chat list don't
// re-render on every keystroke of the other person.
const RealtimeContext = createContext({ connected: false });
const TypingContext = createContext({});
// eslint-disable-next-line react-refresh/only-export-components
export const useRealtime = () => useContext(RealtimeContext);

const NOBODY = [];
/** Names of the people typing in a conversation right now (never the current user). */
// eslint-disable-next-line react-refresh/only-export-components
export function useTypingNames(conversationId) {
  const typing = useContext(TypingContext)[conversationId];
  return useMemo(() => (typing ? Object.values(typing) : NOBODY), [typing]);
}

export function RealtimeProvider({ children }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [connected, setConnected] = useState(false);
  // { [conversationId]: { [accountId]: name } }
  const [typing, setTyping] = useState({});
  const userId = user?.id;

  useEffect(() => {
    if (!userId) return undefined;
    const timers = new Map();          // `${conversationId}:${accountId}` -> timeout that clears the entry
    let hasConnectedOnce = false;

    const stopTyping = (conversationId, accountId) => {
      const key = `${conversationId}:${accountId}`;
      clearTimeout(timers.get(key));
      timers.delete(key);
      setTyping((cur) => {
        if (!cur[conversationId]?.[accountId]) return cur;
        const rest = { ...cur[conversationId] };
        delete rest[accountId];
        if (Object.keys(rest).length === 0) {
          const next = { ...cur };
          delete next[conversationId];
          return next;
        }
        return { ...cur, [conversationId]: rest };
      });
    };

    const refreshAll = () => {
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'unread'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'requestCount'] });
      queryClient.invalidateQueries({ queryKey: ['messages'] });
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
    };

    const handle = (event) => {
      const { type, conversationId, accountId } = event;
      if (type === 'NOTIFICATION') {
        queryClient.invalidateQueries({ queryKey: ['notifications'] });
        queryClient.invalidateQueries({ queryKey: ['friendRequests', 'incoming'] });
        queryClient.invalidateQueries({ queryKey: ['groups', 'invites'] });
        return;
      }
      // Typing only shows a line under the messages: nothing to refetch
      if (type === 'TYPING') {
        if (accountId === userId) return;
        setTyping((cur) => ({ ...cur, [conversationId]: { ...cur[conversationId], [accountId]: event.name } }));
        const key = `${conversationId}:${accountId}`;
        clearTimeout(timers.get(key));
        timers.set(key, setTimeout(() => { timers.delete(key); stopTyping(conversationId, accountId); }, TYPING_MS));
        return;
      }
      if (type === 'READ') {
        queryClient.invalidateQueries({ queryKey: ['conversations', 'reads', conversationId] });
        return;
      }
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'unread'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'requestCount'] });
      if (type === 'MESSAGE') {
        // A new message ends that person's typing line straight away
        if (accountId != null) stopTyping(conversationId, accountId);
        queryClient.invalidateQueries({ queryKey: ['messages', conversationId] });
        // Pin/unpin/recall and replying to a message request also publish MESSAGE events
        queryClient.invalidateQueries({ queryKey: ['conversations', 'pins', conversationId] });
        queryClient.invalidateQueries({ queryKey: ['conversations', 'detail', conversationId] });
        queryClient.invalidateQueries({ queryKey: ['messageSearch', conversationId] });
      } else if (conversationId != null) {
        queryClient.invalidateQueries({ queryKey: ['conversations', 'detail', conversationId] });
        queryClient.invalidateQueries({ queryKey: ['conversations', 'members', conversationId] });
        queryClient.invalidateQueries({ queryKey: ['conversations', 'pins', conversationId] });
      }
    };

    const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
    const client = new Client({
      brokerURL: `${scheme}://${window.location.host}/ws`,
      reconnectDelay: 5000,
      // Read the token on every (re)connect, so a refreshed token is picked up
      beforeConnect: () => {
        const token = tokenStorage.getAccess();
        client.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {};
      },
      onConnect: () => {
        setConnected(true);
        client.subscribe('/user/queue/events', (frame) => {
          try {
            handle(JSON.parse(frame.body));
          } catch {
            // Ignore malformed realtime frames
          }
        });
        if (hasConnectedOnce) refreshAll();   // catch up on anything missed while offline
        hasConnectedOnce = true;
      },
      onWebSocketClose: () => setConnected(false),
      onStompError: () => {
        // Usually an expired access token. Any API call makes Axios refresh it,
        // and the next automatic reconnect uses the new token (decision 10).
        api.get('/notifications/unread-count').catch(() => {});
      },
    });

    client.activate();
    return () => {
      timers.forEach(clearTimeout);
      setConnected(false);
      setTyping({});
      client.deactivate();
    };
  }, [userId, queryClient]);

  const value = useMemo(() => ({ connected }), [connected]);
  return (
    <RealtimeContext.Provider value={value}>
      <TypingContext.Provider value={typing}>{children}</TypingContext.Provider>
    </RealtimeContext.Provider>
  );
}
