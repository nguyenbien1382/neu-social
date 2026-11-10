import { createContext, useContext, useEffect, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { useQueryClient } from '@tanstack/react-query';
import api from '../api/axios';
import { tokenStorage } from '../utils/tokenStorage';
import { useAuth } from '../context/AuthContext';

const RealtimeContext = createContext({ connected: false });
// eslint-disable-next-line react-refresh/only-export-components
export const useRealtime = () => useContext(RealtimeContext);

export function RealtimeProvider({ children }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [connected, setConnected] = useState(false);
  const userId = user?.id;

  useEffect(() => {
    if (!userId) return undefined;

    const refreshAll = () => {
      queryClient.invalidateQueries({ queryKey: ['conversations'] });
      queryClient.invalidateQueries({ queryKey: ['messages'] });
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
    };

    const handle = (event) => {
      if (event.type === 'NOTIFICATION') {
        queryClient.invalidateQueries({ queryKey: ['notifications'] });
        return;
      }
      queryClient.invalidateQueries({ queryKey: ['conversations'] });
      if (event.type === 'MESSAGE') {
        queryClient.invalidateQueries({ queryKey: ['messages', event.conversationId] });
      }
    };

    const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
    const client = new Client({
      brokerURL: `${scheme}://${window.location.host}/ws`,
      reconnectDelay: 5000,
      // Read the token on every (re)connect, so a refreshed token is picked up
      beforeConnect: () => {
        client.connectHeaders = { Authorization: `Bearer ${tokenStorage.getAccess()}` };
      },
      onConnect: () => {
        setConnected(true);
        client.subscribe('/user/queue/events', (frame) => handle(JSON.parse(frame.body)));
        refreshAll();                     // catch up on anything missed while offline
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
      setConnected(false);
      client.deactivate();
    };
  }, [userId, queryClient]);

  return <RealtimeContext.Provider value={{ connected }}>{children}</RealtimeContext.Provider>;
}
