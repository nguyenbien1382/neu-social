import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { interactionApi } from '../api/interactionApi';
import { patchComment, patchPost } from './postCache';

// ---------- likes (instant update, decision 1) ----------

export function useToggleLike() {
  const queryClient = useQueryClient();
  return useMutation({
    // `post` is the card's state at click time, so the request matches what the user saw
    mutationFn: ({ post }) => (post.likedByMe ? interactionApi.unlike(post.id) : interactionApi.like(post.id)),
    onMutate: async ({ post }) => {
      await queryClient.cancelQueries({ queryKey: ['post', post.id] });
      const like = !post.likedByMe;
      patchPost(queryClient, post.id, (p) => (
        p.likedByMe === like
          ? {}
          : { likedByMe: like, likeCount: Math.max(0, p.likeCount + (like ? 1 : -1)) }
      ));
    },
    onSuccess: (res, { post }) => {
      // Take the server's count, unless the user has clicked again in the meantime
      patchPost(queryClient, post.id, (p) => (p.likedByMe === res.liked ? { likeCount: res.likeCount } : {}));
      queryClient.invalidateQueries({ queryKey: ['likers', post.id] });
      markStale(queryClient, 'liked');
    },
    onError: (_, { post }) => {
      const like = !post.likedByMe;
      patchPost(queryClient, post.id, (p) => (
        p.likedByMe === like ? { likedByMe: post.likedByMe, likeCount: post.likeCount } : {}
      ));
    },
  });
}

/**
 * The "Đã thích" / "Đã lưu" tabs are now out of date, but refetching the one on screen would make a
 * card vanish the moment you unlike / unsave it, with no way to undo. Reload it next time it opens.
 */
const markStale = (queryClient, kind) =>
  queryClient.invalidateQueries({ queryKey: ['feed', kind], refetchType: 'none' });

// ---------- saved posts (instant update, same as likes) ----------

export function useToggleSave() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ post }) => (post.savedByMe ? interactionApi.unsave(post.id) : interactionApi.save(post.id)),
    onMutate: async ({ post }) => {
      await queryClient.cancelQueries({ queryKey: ['post', post.id] });
      patchPost(queryClient, post.id, () => ({ savedByMe: !post.savedByMe }));
    },
    onSuccess: () => markStale(queryClient, 'saved'),
    onError: (_, { post }) => {
      const save = !post.savedByMe;
      patchPost(queryClient, post.id, (p) => (p.savedByMe === save ? { savedByMe: post.savedByMe } : {}));
    },
  });
}

// ---------- comments ----------

export const useComments = (postId) =>
  useInfiniteQuery({
    queryKey: ['comments', postId],
    queryFn: ({ pageParam }) => interactionApi.comments(postId, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  });

export const useReplies = (commentId) =>
  useInfiniteQuery({
    queryKey: ['replies', commentId],
    queryFn: ({ pageParam }) => interactionApi.replies(commentId, pageParam),
    initialPageParam: null,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  });

export function useCommentMutations(postId) {
  const queryClient = useQueryClient();
  // Replies are nested up to 3 levels, and a change also alters the reply count shown on its parent,
  // which lives in the parent's own list. So refresh every open reply list, not just one.
  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['comments', postId] });
    queryClient.invalidateQueries({ queryKey: ['replies'] });
  };

  const create = useMutation({
    mutationFn: (body) => interactionApi.createComment(postId, body),
    onSuccess: () => {
      refresh();
      patchPost(queryClient, postId, (p) => ({ commentCount: p.commentCount + 1 }));
      // A question with its first comment leaves the "Chưa có ai trả lời" tab next time it opens
      queryClient.invalidateQueries({ queryKey: ['questions'], refetchType: 'none' });
    },
  });

  const update = useMutation({
    mutationFn: ({ id, content }) => interactionApi.updateComment(id, content),
    onSuccess: refresh,
  });

  const remove = useMutation({
    mutationFn: (comment) => interactionApi.deleteComment(comment.id),
    onSuccess: () => {
      refresh();
      // A comment takes all its replies (down to level 3) with it, and replyCount only counts direct
      // children, so re-read the post's real count (and Q&A solved status) across all post views
      ['feed', 'userPosts', 'groupPosts', 'groupPinned', 'coursePosts', 'questions', 'hashtagPosts'].forEach((key) =>
        queryClient.invalidateQueries({ queryKey: [key] }));
      queryClient.invalidateQueries({ queryKey: ['search', 'posts'] });
      queryClient.invalidateQueries({ queryKey: ['search', 'all'] });
      queryClient.invalidateQueries({ queryKey: ['post', Number(postId)] });
    },
  });

  return { create, update, remove };
}

/** Like / unlike a comment, updated on screen before the server answers (same as post likes). */
export function useToggleCommentLike(postId) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (comment) =>
      (comment.likedByMe ? interactionApi.unlikeComment(comment.id) : interactionApi.likeComment(comment.id)),
    onMutate: async (comment) => {
      await queryClient.cancelQueries({ queryKey: ['comments', postId] });
      await queryClient.cancelQueries({ queryKey: ['replies'] });
      const like = !comment.likedByMe;
      patchComment(queryClient, postId, comment.id, (c) => (
        c.likedByMe === like
          ? {}
          : { likedByMe: like, likeCount: Math.max(0, (c.likeCount ?? 0) + (like ? 1 : -1)) }
      ));
    },
    onSuccess: (res, comment) => {
      patchComment(queryClient, postId, comment.id,
        (c) => (c.likedByMe === res.liked ? { likeCount: res.likeCount } : {}));
    },
    onError: (_, comment) => {
      const like = !comment.likedByMe;
      patchComment(queryClient, postId, comment.id,
        (c) => (c.likedByMe === like ? { likedByMe: comment.likedByMe, likeCount: comment.likeCount } : {}));
    },
  });
}

// ---------- shares ----------

export function useSharePost() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ postId, body }) => interactionApi.share(postId, body),
    onSuccess: (_, { postId }) => {
      patchPost(queryClient, postId, (p) => ({ shareCount: p.shareCount + 1 }));
      queryClient.invalidateQueries({ queryKey: ['feed'] });
      queryClient.invalidateQueries({ queryKey: ['userPosts'] });
      queryClient.invalidateQueries({ queryKey: ['groupPosts'] });
    },
  });
}
