import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { groupApi } from '../api/groupApi';
import { searchApi } from '../api/searchApi';
import { useUserList } from './useSocial';

export const useGroup = (id) =>
  useQuery({ queryKey: ['group', Number(id)], queryFn: () => groupApi.get(id), retry: false });

// With a keyword, go through the search endpoint so "toan" also finds "Toán" (same page of GroupResponse)
export const useDiscoverGroups = (filters) =>
  useUserList(['groups', 'discover', filters], (page) =>
    (filters.q?.length >= 2 ? searchApi.groups(filters, page) : groupApi.discover(filters, page)));

export const useMyGroups = (status) =>
  useUserList(['groups', 'mine', status], (page) => groupApi.mine(status, page));

/** All joined groups at once, for the share dialog. */
export const useAllMyGroups = (enabled) =>
  useQuery({
    queryKey: ['groups', 'mine', 'JOINED', 'all'],
    queryFn: () => groupApi.mine('JOINED', 0, 100),
    select: (data) => data.items,
    enabled,
  });

export const useGroupPosts = (groupId, enabled) =>
  useInfiniteQuery({
    queryKey: ['groupPosts', Number(groupId)],
    queryFn: ({ pageParam }) => groupApi.posts(groupId, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled,
  });

export const useGroupMembers = (groupId) =>
  useUserList(['groupMembers', Number(groupId)], (page) => groupApi.members(groupId, page));

export const useGroupRequests = (groupId) =>
  useUserList(['groupRequests', Number(groupId)], (page) => groupApi.requests(groupId, page));

export const useGroupDocuments = (groupId) =>
  useUserList(['groupDocuments', Number(groupId)], (page) => groupApi.documents(groupId, page));

const ACTIONS = {
  join: (id) => groupApi.join(id),
  leave: (id) => groupApi.leave(id),
  remove: (id) => groupApi.remove(id),
  approve: (id, accountId) => groupApi.approve(id, accountId),
  reject: (id, accountId) => groupApi.reject(id, accountId),
  removeMember: (id, accountId) => groupApi.removeMember(id, accountId),
  transferOwner: (id, accountId) => groupApi.transferOwner(id, accountId),
};

/** action.mutate({ action: 'join' }) or action.mutate({ action: 'approve', accountId }) */
export function useGroupAction(groupId) {
  const queryClient = useQueryClient();
  const id = Number(groupId);
  return useMutation({
    mutationFn: ({ action, accountId }) => ACTIONS[action](id, accountId),
    onSettled: () => {
      ['group', 'groupMembers', 'groupRequests', 'groupPosts', 'groupDocuments'].forEach((key) =>
        queryClient.invalidateQueries({ queryKey: [key, id] }));
      queryClient.invalidateQueries({ queryKey: ['groups'] });
      queryClient.invalidateQueries({ queryKey: ['feed'] });
    },
  });
}

export function useSaveGroup() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }) => (id ? groupApi.update(id, body) : groupApi.create(body)),
    onSuccess: (group) => {
      queryClient.setQueryData(['group', group.id], group);
      queryClient.invalidateQueries({ queryKey: ['groups'] });
      queryClient.invalidateQueries({ queryKey: ['groupMembers', group.id] });
      queryClient.invalidateQueries({ queryKey: ['groupRequests', group.id] });
    },
  });
}
