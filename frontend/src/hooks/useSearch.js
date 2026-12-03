import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { searchApi } from '../api/searchApi';
import { useUserList } from './useSocial';

export const MIN_LENGTH = 2;

export const useSuggest = (q, enabled) =>
  useQuery({
    queryKey: ['search', 'suggest', q],
    queryFn: () => searchApi.suggest(q),
    enabled: enabled && q.length >= MIN_LENGTH,
    placeholderData: keepPreviousData,       // no flicker between keystrokes
    staleTime: 30_000,
  });

export const useSearchHistory = (enabled) =>
  useQuery({ queryKey: ['search', 'history'], queryFn: searchApi.history, enabled });

export function useSaveKeyword() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (keyword) => searchApi.saveKeyword(keyword),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['search', 'history'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'suggest'] });
    },
  });
}

/** remove.mutate(id) deletes one keyword, remove.mutate(null) clears them all. */
export function useDeleteHistory() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id) => (id ? searchApi.deleteHistory(id) : searchApi.clearHistory()),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['search', 'history'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'suggest'] });
    },
  });
}

export const useSearchAll = (q) =>
  useQuery({
    queryKey: ['search', 'all', q],
    queryFn: () => searchApi.all(q),
    enabled: q.length >= MIN_LENGTH,
  });

// The four lists below use the page-number helper from Phase 3
export const useSearchUsers = (q, filters) =>
  useUserList(['search', 'users', q, filters], (page) => searchApi.users({ q, ...filters }, page), q.length >= MIN_LENGTH);

export const useSearchPosts = (q, filters) =>
  useUserList(['search', 'posts', q, filters], (page) => searchApi.posts({ q, ...filters }, page), q.length >= MIN_LENGTH);

export const useSearchDocuments = (q, filters) =>
  useUserList(['search', 'documents', q, filters], (page) => searchApi.documents({ q, ...filters }, page), q.length >= MIN_LENGTH);

export const useSearchGroups = (q, filters) =>
  useUserList(['search', 'groups', q, filters], (page) => searchApi.groups({ q, ...filters }, page), q.length >= MIN_LENGTH);
