import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { socialApi } from '../api/socialApi';

export const useRelationship = (userId) =>
  useQuery({
    queryKey: ['relationship', Number(userId)],
    queryFn: () => socialApi.relationship(userId),
    retry: false,
  });

/** One mutation for every action: action.mutate('sendRequest'), action.mutate('block')... */
export function useSocialAction(userId) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (actionName) => socialApi[actionName](userId),
    // onSettled: refresh after success AND after errors such as 409,
    // so the buttons always show the real current state
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ['relationship', Number(userId)] });
      queryClient.invalidateQueries({ queryKey: ['profile', Number(userId)] });
      queryClient.invalidateQueries({ queryKey: ['friends'] });
      queryClient.invalidateQueries({ queryKey: ['friendRequests'] });
      queryClient.invalidateQueries({ queryKey: ['blocks'] });
    },
  });
}

export const useUserList = (queryKey, fetcher, enabled = true) =>
  useInfiniteQuery({
    queryKey,
    queryFn: ({ pageParam }) => fetcher(pageParam),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
    enabled,
  });

/** My friends as a flat list of users (up to 50), for the group chat dialogs. */
export const useAllFriends = (enabled) =>
  useQuery({
    queryKey: ['friends', 'all'],
    queryFn: socialApi.allFriends,
    select: (data) => data.items.map((item) => item.user),
    enabled,
  });

export const useIncomingCount = () =>
  useQuery({
    queryKey: ['friendRequests', 'incoming', 'count'],
    queryFn: () => socialApi.incoming(0),
    select: (data) => data.totalElements,
  });
