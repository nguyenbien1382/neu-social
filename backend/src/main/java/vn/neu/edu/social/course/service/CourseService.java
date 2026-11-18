package vn.neu.edu.social.course.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.course.dto.CourseResponse;
import vn.neu.edu.social.course.entity.CourseFollow;
import vn.neu.edu.social.course.repository.CourseFollowRepository;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.profile.entity.Course;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.social.service.SocialGuard;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Course pages: browsing courses, following them, and the numbers shown on a course card. */
@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepository;
    private final CourseFollowRepository followRepository;
    private final PostRepository postRepository;
    private final StudyGroupRepository groupRepository;
    private final SocialGuard socialGuard;

    @Transactional(readOnly = true)
    public PageResponse<CourseResponse> browse(AuthUser me, String q, Long facultyId, boolean followedOnly,
                                               int page, int size) {
        String text = q == null ? "" : q.trim().toLowerCase();
        String pattern = "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Page<Course> p = followRepository.browse(me.id(), pattern, facultyId, followedOnly, PageRequest.of(page, size));
        return PageResponse.of(p, toResponses(p.getContent(), me));
    }

    @Transactional(readOnly = true)
    public CourseResponse get(AuthUser me, Long courseId) {
        return toResponses(List.of(require(courseId)), me).get(0);
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> followed(AuthUser me) {
        return toResponses(followRepository.findFollowedCourses(me.id()), me);
    }

    @Transactional
    public CourseResponse follow(AuthUser me, Long courseId, boolean follow) {
        Course course = require(courseId);
        CourseFollow.Id id = new CourseFollow.Id(me.id(), courseId);
        if (follow) {
            socialGuard.requireActive(me.id());
            if (!followRepository.existsById(id)) followRepository.save(new CourseFollow(me.id(), courseId));
        } else if (followRepository.existsById(id)) {
            followRepository.deleteById(id);
        }
        followRepository.flush();
        return toResponses(List.of(course), me).get(0);
    }

    public Course require(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Học phần không tồn tại"));
    }

    private List<CourseResponse> toResponses(List<Course> courses, AuthUser me) {
        if (courses.isEmpty()) return List.of();
        List<Long> ids = courses.stream().map(Course::getId).toList();
        Map<Long, Long> followers = toMap(followRepository.countByCourseIds(ids));
        Map<Long, Long> posts = toMap(postRepository.countByCourseIds(ids, PostStatus.VISIBLE));
        Map<Long, Long> groups = toMap(groupRepository.countByCourseIds(ids, GroupStatus.ACTIVE));
        Set<Long> mine = new HashSet<>(followRepository.findFollowedIds(me.id(), ids));
        return courses.stream().map(c -> new CourseResponse(c.getId(), c.getCode(), c.getName(), c.getCredits(),
                new LookupItem(c.getFaculty().getId(), c.getFaculty().getCode(), c.getFaculty().getName()),
                followers.getOrDefault(c.getId(), 0L), posts.getOrDefault(c.getId(), 0L),
                groups.getOrDefault(c.getId(), 0L), mine.contains(c.getId()))).toList();
    }

    private Map<Long, Long> toMap(List<IdCount> rows) {
        return rows.stream().collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }
}
