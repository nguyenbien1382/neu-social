import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminApi } from '../api/adminApi';
import { catalogApi } from '../api/profileApi';

export const useDashboard = () =>
  useQuery({ queryKey: ['admin', 'dashboard'], queryFn: adminApi.dashboard });

/** One page of an admin list: useAdminList('reports', { status: 'PENDING' }, 0) */
export const useAdminList = (name, params, page) =>
  useQuery({
    queryKey: ['admin', name, params, page],
    queryFn: () => adminApi[name](params, page),
    placeholderData: keepPreviousData,
  });

/** One admin report: useAdminStats('users', { from, to, majorId }) */
export const useAdminStats = (name, params, enabled = true) =>
  useQuery({
    queryKey: ['admin', 'stats', name, params],
    queryFn: () => adminApi.stats(name, params),
    placeholderData: keepPreviousData,
    enabled,
  });

// Every admin action can change several lists and the dashboard, so refresh them all
function useAdminMutation(mutationFn) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: () => {
      ['admin', 'post', 'feed', 'userPosts', 'group', 'groups', 'groupPosts', 'groupPinned',
        'coursePosts', 'questions', 'hashtagPosts', 'comments', 'replies', 'profile', 'search'].forEach((key) =>
        queryClient.invalidateQueries({ queryKey: [key] }));
    },
  });
}

export const useHandleReport = () =>
  useAdminMutation(({ id, body }) => adminApi.handleReport(id, body));

/** moderate.mutate({ target: 'accounts', id, action: 'lock', note }); extra fields go in the body, e.g. days */
export const useModerate = () =>
  useAdminMutation(({ target, id, action, note, ...extra }) => adminApi.moderate(target, id, action, note, extra));

/** Faculties, majors and tags (GET /catalog/...), for the admin catalog page */
export const useCatalog = (kind, enabled = true) =>
  useQuery({ queryKey: ['catalog', kind], queryFn: () => catalogApi[kind](), enabled });

/** save.mutate({ kind, id?, body }) creates (no id) or updates; remove.mutate({ kind, id }) */
export function useCatalogMutations() {
  const queryClient = useQueryClient();
  const refresh = () => {
    // the admin lists plus every picker that reads the catalog (they cache it for the session)
    ['catalog', 'faculties', 'majors', 'tags', 'courses', 'courseList', 'course', 'admin'].forEach((key) =>
      queryClient.invalidateQueries({ queryKey: [key] }));
  };
  const save = useMutation({
    mutationFn: ({ kind, id, body }) => (id ? adminApi.updateCatalog(kind, id, body) : adminApi.createCatalog(kind, body)),
    onSuccess: refresh,
  });
  const remove = useMutation({ mutationFn: ({ kind, id }) => adminApi.deleteCatalog(kind, id), onSuccess: refresh });
  return { save, remove };
}
