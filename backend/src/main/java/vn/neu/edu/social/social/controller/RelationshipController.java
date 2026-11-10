package vn.neu.edu.social.social.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.dto.RelationshipResponse;
import vn.neu.edu.social.social.service.BlockService;
import vn.neu.edu.social.social.service.FollowService;
import vn.neu.edu.social.social.service.RelationshipService;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class RelationshipController {

    private final RelationshipService relationshipService;
    private final FollowService followService;
    private final BlockService blockService;

    @GetMapping("/{id:\\d+}/relationship")
    public ApiResponse<RelationshipResponse> relationship(@AuthenticationPrincipal AuthUser user,
                                                          @PathVariable Long id) {
        return ApiResponse.ok(relationshipService.get(user.id(), id));
    }

    @PostMapping("/{id:\\d+}/follow")
    public ApiResponse<Void> follow(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        followService.follow(user.id(), id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id:\\d+}/follow")
    public ApiResponse<Void> unfollow(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        followService.unfollow(user.id(), id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id:\\d+}/block")
    public ApiResponse<Void> block(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        blockService.block(user.id(), id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id:\\d+}/block")
    public ApiResponse<Void> unblock(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        blockService.unblock(user.id(), id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/blocks")
    public ApiResponse<PageResponse<UserListItem>> blocks(@AuthenticationPrincipal AuthUser user,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(blockService.blockedUsers(user.id(), page, Math.max(1, Math.min(size, 50))));
    }
}