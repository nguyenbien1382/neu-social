package vn.neu.edu.social.course.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.course.dto.CourseResponse;
import vn.neu.edu.social.course.service.CourseService;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.service.PostService;
import vn.neu.edu.social.search.dto.DocumentSearchItem;
import vn.neu.edu.social.search.service.SearchService;

import java.util.List;

/**
 * Course pages (/courses/:id). The groups of a course come from GET /api/groups?courseId=...,
 * its questions from GET /api/posts/questions?courseId=...
 */
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;
    private final PostService postService;
    private final SearchService searchService;

    @GetMapping
    public ApiResponse<PageResponse<CourseResponse>> browse(@AuthenticationPrincipal AuthUser me,
                                                            @RequestParam(required = false) String q,
                                                            @RequestParam(required = false) Long facultyId,
                                                            @RequestParam(defaultValue = "false") boolean followed,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "24") int size) {
        return ApiResponse.ok(courseService.browse(me, q, facultyId, followed, Paging.page(page),
                Paging.size(size, 50)));
    }

    @GetMapping("/followed")
    public ApiResponse<List<CourseResponse>> followed(@AuthenticationPrincipal AuthUser me) {
        return ApiResponse.ok(courseService.followed(me));
    }

    @GetMapping("/{id:\\d+}")
    public ApiResponse<CourseResponse> get(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(courseService.get(me, id));
    }

    @PutMapping("/{id:\\d+}/follow")
    public ApiResponse<CourseResponse> follow(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(courseService.follow(me, id, true));
    }

    @DeleteMapping("/{id:\\d+}/follow")
    public ApiResponse<CourseResponse> unfollow(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(courseService.follow(me, id, false));
    }

    @GetMapping("/{id:\\d+}/posts")
    public ApiResponse<CursorPage<PostResponse>> posts(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                       @RequestParam(required = false) Long before,
                                                       @RequestParam(defaultValue = "10") int size) {
        courseService.require(id);
        return ApiResponse.ok(postService.coursePosts(me, id, before, Math.max(1, Math.min(size, 30))));
    }

    /** The course's document library: files attached to posts about it, newest first. */
    @GetMapping("/{id:\\d+}/documents")
    public ApiResponse<PageResponse<DocumentSearchItem>> documents(@AuthenticationPrincipal AuthUser me,
                                                                   @PathVariable Long id,
                                                                   @RequestParam(required = false) String q,
                                                                   @RequestParam(defaultValue = "0") int page,
                                                                   @RequestParam(defaultValue = "20") int size) {
        courseService.require(id);
        return ApiResponse.ok(searchService.courseDocuments(me, id, q, Math.min(Math.max(page, 0), 100),
                Math.max(1, Math.min(size, 50))));
    }
}
