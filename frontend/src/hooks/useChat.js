import { useRef } from 'react';
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { chatApi } from '../api/chatApi';
import { useRealtime } from '../realtime/RealtimeProvider';

// Poll only while the socket is down (decision 11)
const usePolling = () => (useRealtime().connected ? false : 5000);
const toId = (id) => {
  const n = Number(id);
  return Number.isInteger(n) && n > 0 ? n : null;
};

const selectConversations = (data) => {
  const seen = new Set();
  return data.pages.flatMap((p) => p.items).filter((c) => !seen.has(c.id) && seen.add(c.id));
};

/**
 * My conversations, 20 at a time. `data` is the flat list (deduplicated: a chat that moves to the top
 * between two page loads could show up twice); fetchNextPage / hasNextPage load the rest.
 */
export const useConversations = (requests = false, enabled = true) =>
  useInfiniteQuery({
    queryKey: ['conversations', 'list', requests],
    queryFn: ({ pageParam }) => chatApi.list(pageParam, requests),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
    select: selectConversations,
    enabled,
    refetchInterval: usePolling(),
  });

export const useUnreadConversations = () =>
  useQuery({ queryKey: ['conversations', 'unread'], queryFn: chatApi.unreadCount, refetchInterval: usePolling() });

/** Message requests waiting for me ("Tin nhắn chờ"); they don't count toward the unread badge */
export const useRequestCount = () =>
  useQuery({ queryKey: ['conversations', 'requestCount'], queryFn: chatApi.requestCount, refetchInterval: usePolling() });

/** [{ user, lastReadAt }] for the other members; refreshed by READ events */
export const useReads = (id) => {
  const numId = toId(id);
  return useQuery({
    queryKey: ['conversations', 'reads', numId],
    queryFn: () => chatApi.reads(numId),
    enabled: Boolean(numId),
    refetchInterval: usePolling(),
  });
};

/** Text search inside one conversation (at least 2 characters, accents ignored) */
export const useMessageSearch = (id, q) => {
  const numId = toId(id);
  return useInfiniteQuery({
    queryKey: ['messageSearch', numId, q],
    queryFn: ({ pageParam }) => chatApi.search(numId, q, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled: Boolean(numId) && q.length >= 2,
  });
};

/** accept or decline a message request */
export function useMessageRequest(id) {
  const queryClient = useQueryClient();
  const numId = toId(id);
  return useMutation({
    mutationFn: (accept) => (accept ? chatApi.acceptRequest(numId) : chatApi.declineRequest(numId)),
    onSuccess: (_, accept) => {
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'requestCount'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'unread'] });
      if (accept) {
        queryClient.invalidateQueries({ queryKey: ['conversations', 'detail', numId] });
      } else {
        queryClient.removeQueries({ queryKey: ['conversations', 'detail', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'pins', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'reads', numId] });
        queryClient.removeQueries({ queryKey: ['messages', numId] });
      }
    },
  });
}

/** Returns a function to call on every keystroke; it tells the server at most every 3 s. */
export function useTypingNotifier(id) {
  const numId = toId(id);
  const lastSent = useRef(0);
  const lastId = useRef(numId);
  return () => {
    if (!numId) return;
    if (lastId.current !== numId) {
      lastId.current = numId;
      lastSent.current = 0;
    }
    const now = Date.now();
    if (now - lastSent.current < 3000) return;
    lastSent.current = now;
    chatApi.typing(numId).catch(() => {});
  };
}

export const useConversation = (id) => {
  const numId = toId(id);
  return useQuery({
    queryKey: ['conversations', 'detail', numId],
    queryFn: () => chatApi.get(numId),
    enabled: Boolean(numId),
    retry: false,
  });
};

export const useMessages = (id) => {
  const numId = toId(id);
  return useInfiniteQuery({
    queryKey: ['messages', numId],
    queryFn: ({ pageParam }) => chatApi.messages(numId, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled: Boolean(numId),
    refetchInterval: usePolling(),
  });
};

export const useChatMembers = (id, enabled) => {
  const numId = toId(id);
  return useQuery({
    queryKey: ['conversations', 'members', numId],
    queryFn: () => chatApi.members(numId),
    enabled: Boolean(numId) && enabled,
  });
};

export function useSendMessage(id) {
  const queryClient = useQueryClient();
  const numId = toId(id);
  return useMutation({
    mutationFn: (body) => chatApi.send(numId, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['messages', numId] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'detail', numId] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'unread'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'requestCount'] });
    },
  });
}

export const usePinnedMessages = (id) => {
  const numId = toId(id);
  return useQuery({
    queryKey: ['conversations', 'pins', numId],
    queryFn: () => chatApi.pins(numId),
    enabled: Boolean(numId),
    refetchInterval: usePolling(),
  });
};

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
  const numId = toId(conversationId);
  return useMutation({
    mutationFn: ({ action, ...args }) => MESSAGE_ACTIONS[action](args),
    onSettled: (_, __, { action }) => {
      queryClient.invalidateQueries({ queryKey: ['messages', numId] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      if (['pin', 'unpin', 'recall', 'hide'].includes(action)) {
        queryClient.invalidateQueries({ queryKey: ['conversations', 'pins', numId] });
      }
      if (['edit', 'recall', 'hide'].includes(action)) {
        queryClient.invalidateQueries({ queryKey: ['messageSearch', numId] });
      }
    },
  });
}

export function useMarkRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id) => chatApi.markRead(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'unread'] });
    },
  });
}

/** Opens (or creates) the direct chat with a user and goes to it. */
export function useOpenDirect() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: (accountId) => chatApi.openDirect(accountId),
    onSuccess: (conversation) => {
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      navigate(`/messages/${conversation.id}`);
    },
  });
}

export function useCreateGroupChat() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: (body) => chatApi.createGroup(body),
    onSuccess: (conversation) => {
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      navigate(`/messages/${conversation.id}`);
    },
  });
}

const ACTIONS = {
  rename: (id, { name }) => chatApi.rename(id, name),
  deleteGroup: (id) => chatApi.deleteGroup(id),
  changeAvatar: (id, { avatarFileId }) => chatApi.changeAvatar(id, avatarFileId),
  addMembers: (id, { memberIds }) => chatApi.addMembers(id, memberIds),
  removeMember: (id, { accountId }) => chatApi.removeMember(id, accountId),
  leave: (id) => chatApi.leave(id),
  mute: (id, { muted }) => chatApi.mute(id, muted),
  clearDirect: (id) => chatApi.clearDirect(id),
  blockMessages: (id) => chatApi.blockMessages(id),
  unblockMessages: (id) => chatApi.unblockMessages(id),
};

/** action.mutate({ action: 'mute', muted: true }) */
export function useChatAction(id) {
  const queryClient = useQueryClient();
  const numId = toId(id);
  return useMutation({
    mutationFn: ({ action, ...args }) => ACTIONS[action](numId, args),
    onSettled: (_, error, { action }) => {
      queryClient.invalidateQueries({ queryKey: ['conversations', 'list'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'unread'] });
      queryClient.invalidateQueries({ queryKey: ['conversations', 'requestCount'] });
      if ((action === 'leave' || action === 'deleteGroup' || action === 'clearDirect') && !error) {
        queryClient.removeQueries({ queryKey: ['conversations', 'detail', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'members', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'pins', numId] });
        queryClient.removeQueries({ queryKey: ['conversations', 'reads', numId] });
        queryClient.removeQueries({ queryKey: ['messages', numId] });
        queryClient.removeQueries({ queryKey: ['messageSearch', numId] });
      } else {
        queryClient.invalidateQueries({ queryKey: ['conversations', 'detail', numId] });
        queryClient.invalidateQueries({ queryKey: ['conversations', 'members', numId] });
        if (action === 'blockMessages' || action === 'unblockMessages') {
          queryClient.invalidateQueries({ queryKey: ['conversations', 'reads', numId] });
          queryClient.invalidateQueries({ queryKey: ['chatBlocks'] });
        }
      }
    },
  });
}
