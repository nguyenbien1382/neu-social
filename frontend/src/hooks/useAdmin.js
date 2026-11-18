import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminApi } from '../api/adminApi';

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
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin'] }),
  });
}

export const useHandleReport = () =>
  useAdminMutation(({ id, body }) => adminApi.handleReport(id, body));

/** moderate.mutate({ target: 'accounts', id, action: 'lock', note }) */
export const useModerate = () =>
  useAdminMutation(({ target, id, action, note }) => adminApi.moderate(target, id, action, note));
