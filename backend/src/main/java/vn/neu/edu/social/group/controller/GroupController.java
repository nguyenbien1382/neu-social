package vn.neu.edu.social.group.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.group.dto.GroupDocumentItem;
import vn.neu.edu.social.group.dto.GroupRequest;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.dto.DeadlineRequest;
import vn.neu.edu.social.group.dto.DeadlineResponse;
import vn.neu.edu.social.group.dto.GroupInviteItem;
import vn.neu.edu.social.group.service.DeadlineService;
import vn.neu.edu.social.group.service.GroupService;
import vn.neu.edu.social.group.service.MembershipService;

import java.util.List;
import vn.neu.edu.social.post.dto.PostRequest;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.service.PostService;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupController {

    private final GroupService groupService;
    private final PostService postService;
    private final MembershipService membershipService;
    private final DeadlineService deadlineService;

    @PostMapping
    public ApiResponse<GroupResponse> create(@AuthenticationPrincipal AuthUser user,
                                             @Valid @RequestBody GroupRequest req) {
        return ApiResponse.ok(groupService.create(user, req));
    }

    @GetMapping
    public ApiResponse<PageResponse<GroupResponse>> discover(@AuthenticationPrincipal AuthUser user,
                                                             @RequestParam(required = false) String q,
                                                             @RequestParam(required = false) Long courseId,
                                                             @RequestParam(required = false) Long majorId,
                                                             @RequestParam(required = false) Short cohort,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(groupService.discover(user, q, courseId, majorId, cohort, Paging.page(page), cap(size)));
    }

    @GetMapping("/mine")
    public ApiResponse<PageResponse<GroupResponse>> mine(@AuthenticationPrincipal AuthUser user,
                                                         @RequestParam(defaultValue = "JOINED") MemberStatus status,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(groupService.mine(user, status, Paging.page(page), Paging.size(size, 100)));
    }

    /** Groups to join: by followed courses, my major and cohort, and where my friends are. */
    @GetMapping("/suggested")
    public ApiResponse<List<GroupResponse>> suggested(@AuthenticationPrincipal AuthUser user,
                                                      @RequestParam(defaultValue = "6") int size) {
        return ApiResponse.ok(groupService.suggested(user, Math.max(1, Math.min(size, 20))));
    }

    @GetMapping("/invites")
    public ApiResponse<PageResponse<GroupInviteItem>> invites(@AuthenticationPrincipal AuthUser user,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(membershipService.myInvites(user, Paging.page(page), cap(size)));
    }

    /** My coming deadlines in every group I joined (next 30 days). */
    @GetMapping("/deadlines/upcoming")
    public ApiResponse<List<DeadlineResponse>> myDeadlines(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(deadlineService.myUpcoming(user));
    }

    @GetMapping("/{id:\\d+}/deadlines")
    public ApiResponse<List<DeadlineResponse>> deadlines(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                         @RequestParam(defaultValue = "false") boolean past) {
        return ApiResponse.ok(deadlineService.list(user, id, past));
    }

    @PostMapping("/{id:\\d+}/deadlines")
    public ApiResponse<DeadlineResponse> createDeadline(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                        @Valid @RequestBody DeadlineRequest req) {
        return ApiResponse.ok(deadlineService.create(user, id, req));
    }

    @DeleteMapping("/{id:\\d+}/deadlines/{deadlineId:\\d+}")
    public ApiResponse<Void> deleteDeadline(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                            @PathVariable Long deadlineId) {
        deadlineService.delete(user, id, deadlineId);
        return ApiResponse.ok(null);
    }

    /** Pinned announcements, shown above the group's posts. */
    @GetMapping("/{id:\\d+}/pinned")
    public ApiResponse<List<PostResponse>> pinned(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(postService.pinnedPosts(user, id));
    }

    @GetMapping("/{id:\\d+}")
    public ApiResponse<GroupResponse> get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(groupService.get(user, id));
    }

    @PutMapping("/{id:\\d+}")
    public ApiResponse<GroupResponse> update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                             @Valid @RequestBody GroupRequest req) {
        return ApiResponse.ok(groupService.update(user, id, req));
    }

    @DeleteMapping("/{id:\\d+}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        groupService.delete(user, id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id:\\d+}/posts")
    public ApiResponse<CursorPage<PostResponse>> posts(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                       @RequestParam(required = false) Long before,
                                                       @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.groupPosts(user, id, before, Math.max(1, Math.min(size, 30))));
    }

    @PostMapping("/{id:\\d+}/posts")
    public ApiResponse<PostResponse> createPost(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                @Valid @RequestBody PostRequest req) {
        return ApiResponse.ok(postService.createInGroup(user, id, req));
    }

    @GetMapping("/{id:\\d+}/documents")
    public ApiResponse<PageResponse<GroupDocumentItem>> documents(@AuthenticationPrincipal AuthUser user,
                                                                  @PathVariable Long id,
                                                                  @RequestParam(defaultValue = "0") int page,
                                                                  @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(groupService.documents(user, id, Paging.page(page), cap(size)));
    }

    private int cap(int size) { return Paging.size(size, 50); }
}
