import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { groupApi } from '../api/groupApi';
import { searchApi } from '../api/searchApi';
import { useUserList } from './useSocial';

const isValidId = (id) => Number.isInteger(Number(id)) && Number(id) > 0;
const selectItems = (data) => data.items;

export const useGroup = (id) =>
  useQuery({ queryKey: ['group', Number(id)], queryFn: () => groupApi.get(id), enabled: isValidId(id), retry: false });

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
    select: selectItems,
    enabled,
  });

export const useGroupPosts = (groupId, enabled) =>
  useInfiniteQuery({
    queryKey: ['groupPosts', Number(groupId)],
    queryFn: ({ pageParam }) => groupApi.posts(groupId, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled: isValidId(groupId) && enabled,
  });

export const useGroupMembers = (groupId) =>
  useUserList(['groupMembers', Number(groupId)], (page) => groupApi.members(groupId, page), isValidId(groupId));

export const useGroupRequests = (groupId) =>
  useUserList(['groupRequests', Number(groupId)], (page) => groupApi.requests(groupId, page), isValidId(groupId));

export const useGroupDocuments = (groupId) =>
  useUserList(['groupDocuments', Number(groupId)], (page) => groupApi.documents(groupId, page), isValidId(groupId));

export const useGroupBans = (groupId, enabled = true) =>
  useUserList(['groupBans', Number(groupId)], (page) => groupApi.bans(groupId, page), isValidId(groupId) && enabled);

/** Friends with their status for this group: CAN_INVITE, MEMBER, PENDING, INVITED, BANNED, NOT_FRIEND */
export const useInviteCandidates = (groupId, enabled) =>
  useQuery({
    queryKey: ['groupInviteCandidates', Number(groupId)],
    queryFn: () => groupApi.inviteCandidates(groupId),
    enabled: isValidId(groupId) && enabled,
  });

/** Groups I was invited to: pages of [{ group, invitedAt }] */
export const useMyGroupInvites = () =>
  useUserList(['groups', 'invites'], (page) => groupApi.myInvites(page));

export const useSuggestedGroups = (size = 6) =>
  useQuery({ queryKey: ['groups', 'suggested', size], queryFn: () => groupApi.suggested(size), staleTime: 60_000 });

export const useGroupPinned = (groupId, enabled) =>
  useQuery({
    queryKey: ['groupPinned', Number(groupId)],
    queryFn: () => groupApi.pinned(groupId),
    enabled: isValidId(groupId) && enabled,
  });

export const useGroupDeadlines = (groupId, past = false) =>
  useQuery({
    queryKey: ['groupDeadlines', Number(groupId), past],
    queryFn: () => groupApi.deadlines(groupId, past),
    enabled: isValidId(groupId),
  });

/** My deadlines across all my groups, next 30 days */
export const useUpcomingDeadlines = () =>
  useQuery({ queryKey: ['groupDeadlines', 'upcoming'], queryFn: groupApi.upcomingDeadlines, staleTime: 60_000 });

const ACTIONS = {
  join: (id) => groupApi.join(id),
  leave: (id) => groupApi.leave(id),
  remove: (id) => groupApi.remove(id),
  approve: (id, { accountId }) => groupApi.approve(id, accountId),
  reject: (id, { accountId }) => groupApi.reject(id, accountId),
  removeMember: (id, { accountId, ban, reason }) => groupApi.removeMember(id, accountId, { ban, reason }),
  transferOwner: (id, { accountId }) => groupApi.transferOwner(id, accountId),
  setRole: (id, { accountId, role }) => groupApi.setRole(id, accountId, role),
  ban: (id, { accountId, reason }) => groupApi.ban(id, accountId, reason),
  unban: (id, { accountId }) => groupApi.unban(id, accountId),
  invite: (id, { accountIds }) => groupApi.invite(id, accountIds),
  acceptInvite: (id) => groupApi.acceptInvite(id),
  declineInvite: (id) => groupApi.declineInvite(id),
  createDeadline: (id, { body }) => groupApi.createDeadline(id, body),
  deleteDeadline: (id, { deadlineId }) => groupApi.deleteDeadline(id, deadlineId),
};

const GROUP_KEYS = ['group', 'groupMembers', 'groupRequests', 'groupPosts', 'groupDocuments', 'groupBans',
  'groupInviteCandidates', 'groupPinned', 'groupDeadlines'];

/**
 * action.mutate({ action: 'join' }), action.mutate({ action: 'approve', accountId }),
 * action.mutate({ action: 'removeMember', accountId, ban: true, reason }) ...
 */
export function useGroupAction(groupId) {
  const queryClient = useQueryClient();
  const id = Number(groupId);
  return useMutation({
    mutationFn: ({ action, ...args }) => ACTIONS[action](id, args),
    onSettled: (_, error, { action }) => {
      if (action === 'createDeadline' || action === 'deleteDeadline') {
        queryClient.invalidateQueries({ queryKey: ['groupDeadlines', id] });
        queryClient.invalidateQueries({ queryKey: ['groupDeadlines', 'upcoming'] });
        return;
      }
      if (action === 'remove' && !error) {
        GROUP_KEYS.forEach((key) => queryClient.removeQueries({ queryKey: [key, id] }));
      } else {
        GROUP_KEYS.forEach((key) => queryClient.invalidateQueries({ queryKey: [key, id] }));
      }
      queryClient.invalidateQueries({ queryKey: ['groupDeadlines', 'upcoming'] });
      queryClient.invalidateQueries({ queryKey: ['groups'] });
      queryClient.invalidateQueries({ queryKey: ['feed'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'groups'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'all'] });
      queryClient.invalidateQueries({ queryKey: ['course'] });
      queryClient.invalidateQueries({ queryKey: ['courseList'] });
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
      queryClient.invalidateQueries({ queryKey: ['groupPosts', group.id] });
      queryClient.invalidateQueries({ queryKey: ['feed'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'groups'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'all'] });
      queryClient.invalidateQueries({ queryKey: ['course'] });
      queryClient.invalidateQueries({ queryKey: ['courseList'] });
    },
  });
}
