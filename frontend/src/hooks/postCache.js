// Every infinite list of posts (each page is { items, nextCursor })
const POST_LISTS = [
  ['feed'], ['userPosts'], ['groupPosts'], ['search', 'posts'], ['questions'], ['coursePosts'], ['hashtagPosts'],
];

/** patch(post) returns the fields to change, e.g. (p) => ({ likeCount: p.likeCount + 1 }) */
export function patchPost(queryClient, postId, patch) {
  const numId = Number(postId);
  const apply = (p) => {
    let next = p.id === numId ? { ...p, ...patch(p) } : p;
    if (next.originalPost?.id === numId) {
      next = { ...next, originalPost: { ...next.originalPost, ...patch(next.originalPost) } };
    }
    return next;
  };
  const applyToPages = (data) =>
    data && { ...data, pages: data.pages.map((page) => ({ ...page, items: page.items.map(apply) })) };

  POST_LISTS.forEach((queryKey) => queryClient.setQueriesData({ queryKey }, applyToPages));
  queryClient.setQueriesData({ queryKey: ['search', 'all'] }, (data) =>
    data?.posts?.items ? { ...data, posts: { ...data.posts, items: data.posts.items.map(apply) } } : data);
  queryClient.setQueriesData({ queryKey: ['groupPinned'] }, (list) => list && list.map(apply));
  queryClient.setQueryData(['post', numId], (p) => p && apply(p));
}

/** Puts a fresh PostResponse from the server everywhere the post is shown. */
export const replacePost = (queryClient, post) => patchPost(queryClient, post.id, () => post);

/** patch(comment) for one comment, in the post's comment list and in every open reply list. */
export function patchComment(queryClient, postId, commentId, patch) {
  const apply = (c) => (c.id === commentId ? { ...c, ...patch(c) } : c);
  const applyToPages = (data) =>
    data && { ...data, pages: data.pages.map((page) => ({ ...page, items: page.items.map(apply) })) };
  queryClient.setQueryData(['comments', postId], applyToPages);
  queryClient.setQueriesData({ queryKey: ['replies'] }, applyToPages);
}
