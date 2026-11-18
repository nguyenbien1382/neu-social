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
      queryClient.invalidateQueries({ queryKey: ['people'] });
      queryClient.invalidateQueries({ queryKey: ['suggestions'] });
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

/** All my friends as a flat list of users, for the group chat dialogs. */
export const useAllFriends = (enabled) =>
  useQuery({
    queryKey: ['friends', 'all'],
    queryFn: socialApi.allFriends,
    select: (data) => data.map((item) => item.user),
    enabled,
  });

/** Someone's friends / followers / following / mutual-friends, 20 at a time. */
export const usePeopleList = (userId, kind, enabled = true) =>
  useUserList(['people', Number(userId), kind], (page) => socialApi.userList(userId, kind, page), enabled);

/** People you may know: [{ user, mutualFriends, reason }] */
export const useSuggestions = (size = 5) =>
  useQuery({ queryKey: ['suggestions', size], queryFn: () => socialApi.suggestions(size), staleTime: 60_000 });

export const useIncomingCount = () =>
  useQuery({
    queryKey: ['friendRequests', 'incoming', 'count'],
    queryFn: () => socialApi.incoming(0),
    select: (data) => data.totalElements,
  });
