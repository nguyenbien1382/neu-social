package vn.neu.edu.social.post.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.post.dto.ProfilePhoto;
import vn.neu.edu.social.post.dto.AcceptAnswerRequest;
import vn.neu.edu.social.post.dto.PostRequest;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.dto.VoteRequest;
import vn.neu.edu.social.post.repository.PostHashtagRepository;
import vn.neu.edu.social.post.service.PostService;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final PostHashtagRepository hashtagRepository;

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

    /** Questions to answer: status ALL, UNANSWERED, UNSOLVED or SOLVED, optionally for one course. */
    @GetMapping("/posts/questions")
    public ApiResponse<CursorPage<PostResponse>> questions(@AuthenticationPrincipal AuthUser user,
                                                           @RequestParam(defaultValue = "ALL") String status,
                                                           @RequestParam(required = false) Long courseId,
                                                           @RequestParam(required = false) Long before,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.questions(user, status, courseId, before, cap(size)));
    }

    @PutMapping("/posts/{id:\\d+}/accepted-answer")
    public ApiResponse<PostResponse> acceptAnswer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                  @Valid @RequestBody AcceptAnswerRequest req) {
        return ApiResponse.ok(postService.acceptAnswer(user, id, req.commentId()));
    }

    @DeleteMapping("/posts/{id:\\d+}/accepted-answer")
    public ApiResponse<PostResponse> clearAnswer(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(postService.clearAnswer(user, id));
    }

    @PutMapping("/posts/{id:\\d+}/poll/votes")
    public ApiResponse<PostResponse> vote(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                          @Valid @RequestBody VoteRequest req) {
        return ApiResponse.ok(postService.vote(user, id, req.optionIds()));
    }

    /** Pin a group post as an announcement (owner or moderator). */
    @PutMapping("/posts/{id:\\d+}/pin")
    public ApiResponse<PostResponse> pin(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(postService.pin(user, id, true));
    }

    @DeleteMapping("/posts/{id:\\d+}/pin")
    public ApiResponse<PostResponse> unpin(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(postService.pin(user, id, false));
    }

    @GetMapping("/hashtags/{tag}/posts")
    public ApiResponse<CursorPage<PostResponse>> hashtagPosts(@AuthenticationPrincipal AuthUser user,
                                                              @PathVariable String tag,
                                                              @RequestParam(required = false) Long before,
                                                              @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.hashtagPosts(user, tag, before, cap(size)));
    }

    @GetMapping("/hashtags/trending")
    public ApiResponse<List<HashtagCount>> trending() {
        return ApiResponse.ok(hashtagRepository.trending(LocalDateTime.now().minusDays(7), 10).stream()
                .map(r -> new HashtagCount(r.getTag(), r.getTotal())).toList());
    }

    public record HashtagCount(String tag, long count) {}

    @GetMapping("/users/{id:\\d+}/posts")
    public ApiResponse<CursorPage<PostResponse>> userPosts(@AuthenticationPrincipal AuthUser user,
                                                           @PathVariable Long id,
                                                           @RequestParam(required = false) Long before,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(postService.userPosts(user, id, before, cap(size)));
    }

    @GetMapping("/users/{id:\\d+}/photos")
    public ApiResponse<PageResponse<ProfilePhoto>> userPhotos(@AuthenticationPrincipal AuthUser user,
                                                             @PathVariable Long id,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "24") int size) {
        return ApiResponse.ok(postService.userPhotos(user, id, Paging.page(page), Paging.size(size, 60)));
    }

    private int cap(int size) { return Math.max(1, Math.min(size, 30)); }
}