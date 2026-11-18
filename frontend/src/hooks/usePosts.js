import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { postApi } from '../api/postApi';
import { groupApi } from '../api/groupApi';
import { catalogApi } from '../api/profileApi';

const useCursorList = (queryKey, fetcher, enabled = true) =>
  useInfiniteQuery({
    queryKey,
    queryFn: ({ pageParam }) => fetcher(pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled,
  });

/**
 * kind = 'all' | 'following' | 'saved' | 'liked'. Every feed lives under ['feed', ...], so the
 * existing ['feed'] cache patches (likes, comments, saves) and refreshes reach all of them.
 */
export const useFeed = (kind = 'all') =>
  useCursorList(['feed', kind], (before) => postApi.feed(kind, before));

export const useUserPosts = (userId, enabled) =>
  useCursorList(['userPosts', Number(userId)], (before) => postApi.userPosts(userId, before), enabled);

export const usePost = (id) =>
  useQuery({ queryKey: ['post', Number(id)], queryFn: () => postApi.get(id), retry: false });

export const useTags = () =>
  useQuery({ queryKey: ['tags'], queryFn: catalogApi.tags, staleTime: Infinity });

export const useCourses = () =>
  useQuery({ queryKey: ['courses'], queryFn: () => catalogApi.courses(), staleTime: Infinity });

function useRefreshPosts() {
  const queryClient = useQueryClient();
  return (post) => {
    queryClient.invalidateQueries({ queryKey: ['feed'] });
    queryClient.invalidateQueries({ queryKey: ['userPosts'] });
    queryClient.invalidateQueries({ queryKey: ['groupPosts'] });
    queryClient.invalidateQueries({ queryKey: ['groupDocuments'] });
    if (post) queryClient.setQueryData(['post', post.id], post);
  };
}

export function useCreatePost() {
  const refresh = useRefreshPosts();
  return useMutation({
    mutationFn: ({ groupId, body }) => (groupId ? groupApi.createPost(groupId, body) : postApi.create(body)),
    onSuccess: refresh,
  });
}

export function useUpdatePost() {
  const refresh = useRefreshPosts();
  return useMutation({ mutationFn: ({ id, body }) => postApi.update(id, body), onSuccess: refresh });
}

export function useDeletePost() {
  const queryClient = useQueryClient();
  const refresh = useRefreshPosts();
  return useMutation({
    mutationFn: postApi.remove,
    onSuccess: (_, id) => {
      queryClient.removeQueries({ queryKey: ['post', id] });
      refresh();
    },
  });
}
