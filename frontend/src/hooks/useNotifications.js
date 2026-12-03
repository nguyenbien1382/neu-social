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

export const useNotifications = (enabled) => {
  const { connected } = useRealtime();
  return useInfiniteQuery({
    queryKey: ['notifications', 'list'],
    queryFn: ({ pageParam }) => notificationApi.list(pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled,
    refetchInterval: enabled && !connected ? 5000 : false,
  });
};

/** [{ type, enabled }] for every notification type the user can turn off */
export const useNotificationSettings = () =>
  useQuery({ queryKey: ['notificationSettings'], queryFn: notificationApi.settings });

/** update.mutate([{ type, enabled }]) — only the changed types; the server returns the full list */
export function useUpdateNotificationSettings() {
  const queryClient = useQueryClient();
  const mutationKey = ['notificationSettings', 'update'];
  return useMutation({
    mutationKey,
    mutationFn: notificationApi.updateSettings,
    onMutate: async (changes) => {
      await queryClient.cancelQueries({ queryKey: ['notificationSettings'] });
      const previous = queryClient.getQueryData(['notificationSettings']);
      queryClient.setQueryData(['notificationSettings'], (list) =>
        list?.map((s) => changes.find((c) => c.type === s.type) ?? s));
      return { previous };
    },
    onError: (_, __, context) => {
      if (queryClient.isMutating({ mutationKey }) <= 1 && context?.previous) {
        queryClient.setQueryData(['notificationSettings'], context.previous);
      }
    },
    onSettled: () => {
      if (queryClient.isMutating({ mutationKey }) <= 1) {
        queryClient.invalidateQueries({ queryKey: ['notificationSettings'] });
      }
    },
  });
}

export function useNotificationAction() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id) => (id ? notificationApi.markRead(id) : notificationApi.markAllRead()),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });
}
