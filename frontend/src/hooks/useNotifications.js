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

/** [{ type, enabled }] for every notification type the user can turn off */
export const useNotificationSettings = () =>
  useQuery({ queryKey: ['notificationSettings'], queryFn: notificationApi.settings });

/** update.mutate([{ type, enabled }]) — only the changed types; the server returns the full list */
export function useUpdateNotificationSettings() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: notificationApi.updateSettings,
    onMutate: (changes) => {
      const previous = queryClient.getQueryData(['notificationSettings']);
      queryClient.setQueryData(['notificationSettings'], (list) =>
        list?.map((s) => changes.find((c) => c.type === s.type) ?? s));
      return { previous };
    },
    onError: (_, __, context) => queryClient.setQueryData(['notificationSettings'], context?.previous),
    onSuccess: (list) => queryClient.setQueryData(['notificationSettings'], list),
  });
}

export function useNotificationAction() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id) => (id ? notificationApi.markRead(id) : notificationApi.markAllRead()),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });
}
