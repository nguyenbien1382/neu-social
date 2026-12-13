package vn.neu.edu.social.admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.admin.dto.AdminAccountItem;
import vn.neu.edu.social.admin.dto.AdminCourseItem;
import vn.neu.edu.social.admin.dto.AdminGroupItem;
import vn.neu.edu.social.admin.dto.AdminLogItem;
import vn.neu.edu.social.admin.dto.AdminPostItem;
import vn.neu.edu.social.admin.dto.DashboardResponse;
import vn.neu.edu.social.admin.dto.NoteRequest;
import vn.neu.edu.social.admin.dto.SuspendRequest;
import vn.neu.edu.social.admin.service.AdminQueryService;
import vn.neu.edu.social.admin.service.ModerationService;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.post.entity.PostStatus;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminQueryService queries;
    private final ModerationService moderation;

    @GetMapping("/dashboard")
    public ApiResponse<DashboardResponse> dashboard() {
        return ApiResponse.ok(queries.dashboard());
    }

    @GetMapping("/logs")
    public ApiResponse<PageResponse<AdminLogItem>> logs(@RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(queries.logs(Paging.page(page), cap(size)));
    }

    // ---------- accounts ----------

    @GetMapping("/accounts")
    public ApiResponse<PageResponse<AdminAccountItem>> accounts(@RequestParam(required = false) String q,
                                                                @RequestParam(required = false) AccountStatus status,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(queries.accounts(q, status, Paging.page(page), cap(size)));
    }

    @PostMapping("/accounts/{id}/lock")
    public ApiResponse<Void> lockAccount(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                         @Valid @RequestBody NoteRequest req) {
        moderation.lockAccount(admin, id, req.note(), null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/accounts/{id}/unlock")
    public ApiResponse<Void> unlockAccount(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                           @Valid @RequestBody NoteRequest req) {
        moderation.unlockAccount(admin, id, req.note());
        return ApiResponse.ok(null);
    }

    /** Temporary lock for 1–365 days; the account opens again by itself afterwards. */
    @PostMapping("/accounts/{id}/suspend")
    public ApiResponse<Void> suspend(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                     @Valid @RequestBody SuspendRequest req) {
        moderation.suspendAccount(admin, id, req.note(), req.days(), null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/messages/{id}/hide")
    public ApiResponse<Void> hideMessage(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                         @Valid @RequestBody NoteRequest req) {
        moderation.hideMessage(admin, id, req.note(), null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/messages/{id}/unhide")
    public ApiResponse<Void> unhideMessage(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                           @Valid @RequestBody NoteRequest req) {
        moderation.unhideMessage(admin, id, req.note());
        return ApiResponse.ok(null);
    }

    @PostMapping("/accounts/{id}/warn")
    public ApiResponse<Void> warn(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                  @Valid @RequestBody NoteRequest req) {
        moderation.warnUser(admin, id, req.note(), null);
        return ApiResponse.ok(null);
    }

    // ---------- posts and comments ----------

    @GetMapping("/posts")
    public ApiResponse<PageResponse<AdminPostItem>> posts(@RequestParam(required = false) String q,
                                                          @RequestParam(required = false) String author,
                                                          @RequestParam(required = false) PostStatus status,
                                                          @RequestParam(required = false) Boolean reported,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(queries.posts(q, author, status, reported, Paging.page(page), cap(size)));
    }

    @PostMapping("/posts/{id}/hide")
    public ApiResponse<Void> hidePost(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                      @Valid @RequestBody NoteRequest req) {
        moderation.hidePost(admin, id, req.note(), null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/posts/{id}/unhide")
    public ApiResponse<Void> unhidePost(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                        @Valid @RequestBody NoteRequest req) {
        moderation.unhidePost(admin, id, req.note());
        return ApiResponse.ok(null);
    }

    @PostMapping("/comments/{id}/hide")
    public ApiResponse<Void> hideComment(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                         @Valid @RequestBody NoteRequest req) {
        moderation.hideComment(admin, id, req.note(), null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/comments/{id}/unhide")
    public ApiResponse<Void> unhideComment(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                           @Valid @RequestBody NoteRequest req) {
        moderation.unhideComment(admin, id, req.note());
        return ApiResponse.ok(null);
    }

    // ---------- courses ----------

    @GetMapping("/courses")
    public ApiResponse<PageResponse<AdminCourseItem>> courses(@RequestParam(required = false) String q,
                                                              @RequestParam(required = false) Long facultyId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(queries.courses(q, facultyId, Paging.page(page), cap(size)));
    }

    // ---------- groups ----------

    @GetMapping("/groups")
    public ApiResponse<PageResponse<AdminGroupItem>> groups(@RequestParam(required = false) String q,
                                                            @RequestParam(required = false) GroupStatus status,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(queries.groups(q, status, Paging.page(page), cap(size)));
    }

    @PostMapping("/groups/{id}/lock")
    public ApiResponse<Void> lockGroup(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                       @Valid @RequestBody NoteRequest req) {
        moderation.lockGroup(admin, id, req.note(), null);
        return ApiResponse.ok(null);
    }

    @PostMapping("/groups/{id}/unlock")
    public ApiResponse<Void> unlockGroup(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                         @Valid @RequestBody NoteRequest req) {
        moderation.unlockGroup(admin, id, req.note());
        return ApiResponse.ok(null);
    }

    private int cap(int size) {
        return Paging.size(size, 50);
    }
}
