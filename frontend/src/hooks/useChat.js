import { useRef } from 'react';
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { chatApi } from '../api/chatApi';
import { useRealtime } from '../realtime/RealtimeProvider';

// Poll only while the socket is down (decision 11)
const usePolling = () => (useRealtime().connected ? false : 5000);

/**
 * My conversations, 20 at a time. `data` is the flat list (deduplicated: a chat that moves to the top
 * between two page loads could show up twice); fetchNextPage / hasNextPage load the rest.
 */
export const useConversations = (requests = false) =>
  useInfiniteQuery({
    queryKey: ['conversations', 'list', requests],
    queryFn: ({ pageParam }) => chatApi.list(pageParam, requests),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
    select: (data) => {
      const seen = new Set();
      return data.pages.flatMap((p) => p.items).filter((c) => !seen.has(c.id) && seen.add(c.id));
    },
    refetchInterval: usePolling(),
  });

export const useUnreadConversations = () =>
  useQuery({ queryKey: ['conversations', 'unread'], queryFn: chatApi.unreadCount, refetchInterval: usePolling() });

/** Message requests waiting for me ("Tin nhắn chờ"); they don't count toward the unread badge */
export const useRequestCount = () =>
  useQuery({ queryKey: ['conversations', 'requestCount'], queryFn: chatApi.requestCount, refetchInterval: usePolling() });

/** [{ user, lastReadAt }] for the other members; refreshed by READ events */
export const useReads = (id) =>
  useQuery({ queryKey: ['conversations', 'reads', id], queryFn: () => chatApi.reads(id), enabled: !!id });

/** Text search inside one conversation (at least 2 characters, accents ignored) */
export const useMessageSearch = (id, q) =>
  useInfiniteQuery({
    queryKey: ['messageSearch', id, q],
    queryFn: ({ pageParam }) => chatApi.search(id, q, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled: !!id && q.length >= 2,
  });

/** accept or decline a message request */
export function useMessageRequest(id) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (accept) => (accept ? chatApi.acceptRequest(id) : chatApi.declineRequest(id)),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['conversations'] }),
  });
}

/** Returns a function to call on every keystroke; it tells the server at most every 3 s. */
export function useTypingNotifier(id) {
  const lastSent = useRef(0);
  return () => {
    const now = Date.now();
    if (now - lastSent.current < 3000) return;
    lastSent.current = now;
    chatApi.typing(id).catch(() => {});
  };
}

export const useConversation = (id) =>
  useQuery({
    queryKey: ['conversations', 'detail', id],
    queryFn: () => chatApi.get(id),
    enabled: !!id,
    retry: false,
  });

export const useMessages = (id) =>
  useInfiniteQuery({
    queryKey: ['messages', id],
    queryFn: ({ pageParam }) => chatApi.messages(id, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled: !!id,
    refetchInterval: usePolling(),
  });

export const useChatMembers = (id, enabled) =>
  useQuery({ queryKey: ['conversations', 'members', id], queryFn: () => chatApi.members(id), enabled });

export function useSendMessage(id) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body) => chatApi.send(id, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['messages', id] });
      queryClient.invalidateQueries({ queryKey: ['conversations'] });
    },
  });
}

export const usePinnedMessages = (id) =>
  useQuery({ queryKey: ['conversations', 'pins', id], queryFn: () => chatApi.pins(id), enabled: !!id });

const MESSAGE_ACTIONS = {
  edit: ({ messageId, content }) => chatApi.edit(messageId, content),
  recall: ({ messageId }) => chatApi.recall(messageId),
  hide: ({ messageId }) => chatApi.hide(messageId),
  pin: ({ messageId }) => chatApi.pin(messageId),
  unpin: ({ messageId }) => chatApi.unpin(messageId),
  react: ({ messageId, emoji }) => chatApi.react(messageId, emoji),
  unreact: ({ messageId }) => chatApi.unreact(messageId),
};

/** messageAction.mutate({ action: 'react', messageId, emoji: '👍' }) */
export function useMessageAction(conversationId) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ action, ...args }) => MESSAGE_ACTIONS[action](args),
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ['messages', conversationId] });
      queryClient.invalidateQueries({ queryKey: ['conversations'] });   // preview and pins
    },
  });
}

export function useMarkRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id) => chatApi.markRead(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['conversations'] }),
  });
}

/** Opens (or creates) the direct chat with a user and goes to it. */
export function useOpenDirect() {
  const navigate = useNavigate();
  return useMutation({
    mutationFn: (accountId) => chatApi.openDirect(accountId),
    onSuccess: (conversation) => navigate(`/messages/${conversation.id}`),
  });
}

export function useCreateGroupChat() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: (body) => chatApi.createGroup(body),
    onSuccess: (conversation) => {
      queryClient.invalidateQueries({ queryKey: ['conversations'] });
      navigate(`/messages/${conversation.id}`);
    },
  });
}

const ACTIONS = {
  rename: (id, { name }) => chatApi.rename(id, name),
  changeAvatar: (id, { avatarFileId }) => chatApi.changeAvatar(id, avatarFileId),
  addMembers: (id, { memberIds }) => chatApi.addMembers(id, memberIds),
  removeMember: (id, { accountId }) => chatApi.removeMember(id, accountId),
  leave: (id) => chatApi.leave(id),
  mute: (id, { muted }) => chatApi.mute(id, muted),
};

/** action.mutate({ action: 'mute', muted: true }) */
export function useChatAction(id) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ action, ...args }) => ACTIONS[action](id, args),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['conversations'] }),
  });
}
