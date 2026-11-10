/** patch(post) returns the fields to change, e.g. (p) => ({ likeCount: p.likeCount + 1 }) */
export function patchPost(queryClient, postId, patch) {
  const apply = (p) => (p.id === postId ? { ...p, ...patch(p) } : p);
  const applyToPages = (data) =>
    data && { ...data, pages: data.pages.map((page) => ({ ...page, items: page.items.map(apply) })) };

  queryClient.setQueriesData({ queryKey: ['feed'] }, applyToPages);
  queryClient.setQueriesData({ queryKey: ['userPosts'] }, applyToPages);
  queryClient.setQueriesData({ queryKey: ['groupPosts'] }, applyToPages);
  queryClient.setQueriesData({ queryKey: ['search', 'posts'] }, applyToPages);
  queryClient.setQueriesData({ queryKey: ['search', 'all'] }, (data) =>
    data && { ...data, posts: { ...data.posts, items: data.posts.items.map(apply) } });
  queryClient.setQueryData(['post', postId], (p) => p && apply(p));
}
