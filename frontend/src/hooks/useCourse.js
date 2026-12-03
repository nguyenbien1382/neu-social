import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { courseApi } from '../api/courseApi';
import { useUserList } from './useSocial';
import { useCursorList } from './usePosts';

/** params = { q, facultyId, followed } -> pages of CourseResponse */
export const useCourseList = (params) =>
  useUserList(['courseList', params], (page) => courseApi.list(params, page));

export const useFollowedCourses = (enabled = true) =>
  useQuery({ queryKey: ['courses', 'followed'], queryFn: courseApi.followed, enabled });

const isValidId = (id) => Number.isInteger(Number(id)) && Number(id) > 0;

export const useCourse = (id) =>
  useQuery({
    queryKey: ['course', Number(id)],
    queryFn: () => courseApi.get(id),
    enabled: isValidId(id),
    retry: false,
  });

export const useCoursePosts = (id) =>
  useCursorList(['coursePosts', Number(id)], (before) => courseApi.posts(id, before), isValidId(id));

export const useCourseDocuments = (id, q) =>
  useUserList(['courseDocuments', Number(id), q], (page) => courseApi.documents(id, q ? { q } : {}, page), isValidId(id));

/** follow.mutate(course) follows or unfollows, whichever it isn't */
export function useToggleFollowCourse() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (course) => (course.followedByMe ? courseApi.unfollow(course.id) : courseApi.follow(course.id)),
    onSuccess: (course) => {
      queryClient.setQueryData(['course', course.id], course);
      queryClient.setQueriesData({ queryKey: ['courseList'] }, (data) => data && {
        ...data,
        pages: data.pages.map((p) => ({ ...p, items: p.items.map((c) => (c.id === course.id ? course : c)) })),
      });
      queryClient.invalidateQueries({ queryKey: ['courseList'] });
      queryClient.invalidateQueries({ queryKey: ['courses', 'followed'] });
      // the home feed also shows public posts about followed courses
      queryClient.invalidateQueries({ queryKey: ['feed'] });
    },
  });
}
