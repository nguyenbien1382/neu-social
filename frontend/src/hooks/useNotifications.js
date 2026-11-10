import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { notificationApi } from '../api/notificationApi';
import { useRealtime } from '../realtime/RealtimeProvider';

export const useUnreadNotifications = () => {
  const { connected } = useRealtime();
  return useQuery({
    queryKey: ['notifications', 'unread'],
    queryFn: notificationApi.unreadCount,
    refetchInterval: connected ? false : 5000,
  });
};

export const useNotifications = (enabled) =>
  useInfiniteQuery({
    queryKey: ['notifications', 'list'],
    queryFn: ({ pageParam }) => notificationApi.list(pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled,
  });

export function useNotificationAction() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id) => (id ? notificationApi.markRead(id) : notificationApi.markAllRead()),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });
}
