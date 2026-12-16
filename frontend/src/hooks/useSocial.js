import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { socialApi } from '../api/socialApi';

const isValidId = (id) => Number.isInteger(Number(id)) && Number(id) > 0;
const selectUsers = (data) => data.map((item) => item.user);
const selectIncomingCount = (data) => data.pages[0]?.totalElements ?? 0;

export const useRelationship = (userId) =>
  useQuery({
    queryKey: ['relationship', Number(userId)],
    queryFn: () => socialApi.relationship(userId),
    enabled: isValidId(userId),
    retry: false,
  });

/** One mutation for every action: action.mutate('sendRequest'), action.mutate('block')... */
export function useSocialAction(userId) {
  const queryClient = useQueryClient();
  const numId = Number(userId);
  return useMutation({
    mutationFn: (actionName) => socialApi[actionName](userId),
    // onSettled: refresh after success AND after errors such as 409,
    // so the buttons always show the real current state
    onSettled: (_, __, actionName) => {
      queryClient.invalidateQueries({ queryKey: ['relationship', numId] });
      queryClient.invalidateQueries({ queryKey: ['profile', numId] });
      queryClient.invalidateQueries({ queryKey: ['userPosts', numId] });
      queryClient.invalidateQueries({ queryKey: ['userPhotos', numId] });
      queryClient.invalidateQueries({ queryKey: ['feed'] });
      queryClient.invalidateQueries({ queryKey: ['friends'] });
      queryClient.invalidateQueries({ queryKey: ['friendRequests'] });
      queryClient.invalidateQueries({ queryKey: ['blocks'] });
      queryClient.invalidateQueries({ queryKey: ['chatBlocks'] });
      queryClient.invalidateQueries({ queryKey: ['people'] });
      queryClient.invalidateQueries({ queryKey: ['suggestions'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'users'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'all'] });
      queryClient.invalidateQueries({ queryKey: ['groupInviteCandidates'] });
      // Accepting a friend request moves any pending message request into the normal inbox
      if (actionName === 'accept' || actionName === 'sendRequest'
          || actionName === 'blockMessages' || actionName === 'unblockMessages') {
        queryClient.invalidateQueries({ queryKey: ['conversations'] });
      }
      if (actionName === 'block' || actionName === 'unblock') {
        ['conversations', 'notifications', 'groups', 'groupPosts', 'groupPinned', 'coursePosts',
          'questions', 'hashtagPosts', 'post', 'comments', 'replies'].forEach((key) =>
          queryClient.invalidateQueries({ queryKey: [key] }));
      }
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
    select: selectUsers,
    enabled,
  });

/** Someone's friends / followers / following / mutual-friends, 20 at a time. */
export const usePeopleList = (userId, kind, enabled = true) =>
  useUserList(
    ['people', Number(userId), kind],
    (page) => socialApi.userList(userId, kind, page),
    isValidId(userId) && enabled,
  );

/** People you may know: [{ user, mutualFriends, reason }] */
export const useSuggestions = (size = 5) =>
  useQuery({ queryKey: ['suggestions', size], queryFn: () => socialApi.suggestions(size), staleTime: 60_000 });

// Shares the ['friendRequests', 'incoming'] cache with FriendsPage so opening Friends doesn't refetch twice
export const useIncomingCount = () =>
  useInfiniteQuery({
    queryKey: ['friendRequests', 'incoming'],
    queryFn: ({ pageParam }) => socialApi.incoming(pageParam),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
    select: selectIncomingCount,
  });
