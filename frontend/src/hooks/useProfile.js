import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { catalogApi, profileApi } from '../api/profileApi';
import { useAuth } from '../context/AuthContext';

const isValidId = (id) => Number.isInteger(Number(id)) && Number(id) > 0;

export const useProfile = (id) =>
  useQuery({ queryKey: ['profile', Number(id)], queryFn: () => profileApi.get(id), enabled: isValidId(id) });

export const useMyProfile = () =>
  useQuery({ queryKey: ['profile', 'me'], queryFn: profileApi.getMine });

/** Someone's photos, 24 at a time (fetchNextPage while hasNextPage) */
export const useUserPhotos = (id, enabled = true) =>
  useInfiniteQuery({
    queryKey: ['userPhotos', Number(id)],
    queryFn: ({ pageParam }) => profileApi.photos(id, pageParam),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
    enabled: isValidId(id) && enabled,
  });

export const useFaculties = () =>
  useQuery({ queryKey: ['faculties'], queryFn: catalogApi.faculties, staleTime: Infinity });

export const useMajors = () =>
  useQuery({ queryKey: ['majors'], queryFn: catalogApi.majors, staleTime: Infinity });

export function useUpdateProfile() {
  const queryClient = useQueryClient();
  const { updateUser } = useAuth();
  return useMutation({
    mutationFn: profileApi.updateMine,
    onSuccess: (profile) => {
      queryClient.setQueryData(['profile', 'me'], profile);
      queryClient.setQueryData(['profile', profile.id], profile);
      updateUser({ fullName: profile.fullName, avatarUrl: profile.avatarUrl });
    },
  });
}