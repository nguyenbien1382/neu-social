package vn.neu.edu.social.post.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.post.dto.PostRequest;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.service.PostService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @PostMapping("/posts")
    public ApiResponse<PostResponse> create(@AuthenticationPrincipal AuthUser user,
                                            @Valid @RequestBody PostRequest req) {
        return ApiResponse.ok(postService.create(user, req));
    }

    @GetMapping("/posts/feed")
    public ApiResponse<CursorPage<PostResponse>> feed(@AuthenticationPrincipal AuthUser user,
                                                      @RequestParam(required = false) Long before,
                                                      @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.feed(user, before, cap(size)));
    }

    @GetMapping("/posts/feed/following")
    public ApiResponse<CursorPage<PostResponse>> followingFeed(@AuthenticationPrincipal AuthUser user,
                                                               @RequestParam(required = false) Long before,
                                                               @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.followingFeed(user, before, cap(size)));
    }

    @GetMapping("/posts/feed/saved")
    public ApiResponse<CursorPage<PostResponse>> savedFeed(@AuthenticationPrincipal AuthUser user,
                                                           @RequestParam(required = false) Long before,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.savedFeed(user, before, cap(size)));
    }

    @GetMapping("/posts/feed/liked")
    public ApiResponse<CursorPage<PostResponse>> likedFeed(@AuthenticationPrincipal AuthUser user,
                                                           @RequestParam(required = false) Long before,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.likedFeed(user, before, cap(size)));
    }

    @GetMapping("/posts/{id:\\d+}")
    public ApiResponse<PostResponse> get(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(postService.get(user, id));
    }

    @PutMapping("/posts/{id:\\d+}")
    public ApiResponse<PostResponse> update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                            @Valid @RequestBody PostRequest req) {
        return ApiResponse.ok(postService.update(user, id, req));
    }

    @DeleteMapping("/posts/{id:\\d+}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        postService.delete(user, id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/users/{id:\\d+}/posts")
    public ApiResponse<CursorPage<PostResponse>> userPosts(@AuthenticationPrincipal AuthUser user,
                                                           @PathVariable Long id,
                                                           @RequestParam(required = false) Long before,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.userPosts(user, id, before, cap(size)));
    }

    private int cap(int size) { return Math.max(1, Math.min(size, 30)); }
}