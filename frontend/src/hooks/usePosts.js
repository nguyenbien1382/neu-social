import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { postApi } from '../api/postApi';
import { groupApi } from '../api/groupApi';
import { catalogApi } from '../api/profileApi';
import { replacePost } from './postCache';

export const useCursorList = (queryKey, fetcher, enabled = true) =>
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

const isValidId = (id) => Number.isInteger(Number(id)) && Number(id) > 0;

export const useUserPosts = (userId, enabled) =>
  useCursorList(['userPosts', Number(userId)], (before) => postApi.userPosts(userId, before), isValidId(userId) && enabled);

/** params = { status: ALL | UNANSWERED | UNSOLVED | SOLVED, courseId } */
export const useQuestions = (params) =>
  useCursorList(['questions', params], (before) => postApi.questions(params, before));

export const useHashtagPosts = (tag) =>
  useCursorList(['hashtagPosts', (tag ?? '').toLowerCase()], (before) => postApi.hashtagPosts(tag, before), Boolean(tag));

export const useTrendingHashtags = () =>
  useQuery({ queryKey: ['hashtags', 'trending'], queryFn: postApi.trendingHashtags, staleTime: 5 * 60_000 });

export const usePost = (id) =>
  useQuery({ queryKey: ['post', Number(id)], queryFn: () => postApi.get(id), enabled: isValidId(id), retry: false });

export const useTags = () =>
  useQuery({ queryKey: ['tags'], queryFn: catalogApi.tags, staleTime: Infinity });

export const useCourses = () =>
  useQuery({ queryKey: ['courses'], queryFn: () => catalogApi.courses(), staleTime: Infinity });

const POST_LIST_KEYS = ['feed', 'userPosts', 'groupPosts', 'groupDocuments', 'groupPinned', 'questions',
  'coursePosts', 'courseDocuments', 'hashtagPosts', 'course', 'courseList', 'userPhotos', 'search', 'hashtags'];

function useRefreshPosts() {
  const queryClient = useQueryClient();
  return (post) => {
    POST_LIST_KEYS.forEach((key) => queryClient.invalidateQueries({ queryKey: [key] }));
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
      queryClient.removeQueries({ queryKey: ['post', Number(id)] });
      refresh();
    },
  });
}

/** vote.mutate({ postId, optionIds }); optionIds = [] takes the vote back */
export function useVotePoll() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ postId, optionIds }) => postApi.vote(postId, optionIds),
    onSuccess: (post) => replacePost(queryClient, post),
  });
}

/** accept.mutate({ postId, commentId }); commentId = null removes the accepted answer */
export function useAcceptAnswer() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ postId, commentId }) =>
      (commentId ? postApi.acceptAnswer(postId, commentId) : postApi.unacceptAnswer(postId)),
    onSuccess: (post) => {
      replacePost(queryClient, post);
      // the "accepted" flag lives on the comments, and the post may move between Q&A filters
      queryClient.invalidateQueries({ queryKey: ['comments', post.id] });
      queryClient.invalidateQueries({ queryKey: ['replies'] });
      queryClient.invalidateQueries({ queryKey: ['questions'] });
    },
  });
}

/** pin.mutate(post) pins or unpins it in its group, whichever it isn't */
export function usePinPost() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (post) => (post.pinned ? postApi.unpin(post.id) : postApi.pin(post.id)),
    onSuccess: (post) => {
      replacePost(queryClient, post);
      queryClient.invalidateQueries({ queryKey: ['groupPinned'] });
    },
  });
}
