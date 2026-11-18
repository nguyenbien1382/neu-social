package vn.neu.edu.social.interaction.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.interaction.dto.CommentLikeResponse;
import vn.neu.edu.social.interaction.dto.CommentRequest;
import vn.neu.edu.social.interaction.dto.CommentResponse;
import vn.neu.edu.social.interaction.dto.CommentUpdateRequest;
import vn.neu.edu.social.interaction.service.CommentService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @GetMapping("/posts/{id:\\d+}/comments")
    public ApiResponse<CursorPage<CommentResponse>> list(@AuthenticationPrincipal AuthUser user,
                                                         @PathVariable Long id,
                                                         @RequestParam(required = false) Long before,
                                                         @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(commentService.topLevel(user, id, before, cap(size)));
    }

    @PostMapping("/posts/{id:\\d+}/comments")
    public ApiResponse<CommentResponse> create(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                               @Valid @RequestBody CommentRequest req) {
        return ApiResponse.ok(commentService.create(user, id, req));
    }

    @GetMapping("/comments/{id:\\d+}/replies")
    public ApiResponse<CursorPage<CommentResponse>> replies(@AuthenticationPrincipal AuthUser user,
                                                            @PathVariable Long id,
                                                            @RequestParam(required = false) Long after,
                                                            @RequestParam(defaultValue = "50") int size) {
        return ApiResponse.ok(commentService.replies(user, id, after, cap(size)));
    }

    @PutMapping("/comments/{id:\\d+}")
    public ApiResponse<CommentResponse> update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                               @Valid @RequestBody CommentUpdateRequest req) {
        return ApiResponse.ok(commentService.update(user, id, req));
    }

    @PutMapping("/comments/{id:\\d+}/like")
    public ApiResponse<CommentLikeResponse> like(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(commentService.like(user, id));
    }

    @DeleteMapping("/comments/{id:\\d+}/like")
    public ApiResponse<CommentLikeResponse> unlike(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(commentService.unlike(user, id));
    }

    @DeleteMapping("/comments/{id:\\d+}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        commentService.delete(user, id);
        return ApiResponse.ok(null);
    }

    private int cap(int size) { return Math.max(1, Math.min(size, 50)); }
}
