package vn.neu.edu.social.interaction.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.interaction.dto.LikeResponse;
import vn.neu.edu.social.interaction.dto.SaveResponse;
import vn.neu.edu.social.interaction.dto.ShareRequest;
import vn.neu.edu.social.interaction.service.LikeService;
import vn.neu.edu.social.interaction.service.SaveService;
import vn.neu.edu.social.interaction.service.ShareService;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.social.dto.UserListItem;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class InteractionController {

    private final LikeService likeService;
    private final ShareService shareService;
    private final SaveService saveService;

    @PutMapping("/{id:\\d+}/like")
    public ApiResponse<LikeResponse> like(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(likeService.like(user, id));
    }

    @DeleteMapping("/{id:\\d+}/like")
    public ApiResponse<LikeResponse> unlike(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(likeService.unlike(user, id));
    }

    @PutMapping("/{id:\\d+}/save")
    public ApiResponse<SaveResponse> save(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(saveService.save(user, id));
    }

    @DeleteMapping("/{id:\\d+}/save")
    public ApiResponse<SaveResponse> unsave(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(saveService.unsave(user, id));
    }

    @GetMapping("/{id:\\d+}/likes")
    public ApiResponse<PageResponse<UserListItem>> likers(@AuthenticationPrincipal AuthUser user,
                                                          @PathVariable Long id,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(likeService.likers(user, id, Paging.page(page), Paging.size(size, 50)));
    }

    @PostMapping("/{id:\\d+}/share")
    public ApiResponse<PostResponse> share(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                           @Valid @RequestBody ShareRequest req) {
        return ApiResponse.ok(shareService.share(user, id, req));
    }
}
