package vn.neu.edu.social.social.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.dto.RelationshipResponse;
import vn.neu.edu.social.social.service.BlockService;
import vn.neu.edu.social.social.service.FollowService;
import vn.neu.edu.social.social.service.RelationshipService;
import vn.neu.edu.social.social.service.SocialListService;
import vn.neu.edu.social.social.dto.PersonSuggestion;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class RelationshipController {

    private final RelationshipService relationshipService;
    private final FollowService followService;
    private final BlockService blockService;
    private final SocialListService listService;

    @GetMapping("/{id:\\d+}/relationship")
    public ApiResponse<RelationshipResponse> relationship(@AuthenticationPrincipal AuthUser user,
                                                          @PathVariable Long id) {
        return ApiResponse.ok(relationshipService.get(user, id));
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

    @PostMapping("/{id:\\d+}/chat-block")
    public ApiResponse<Void> blockMessages(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        blockService.blockMessages(user.id(), id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id:\\d+}/chat-block")
    public ApiResponse<Void> unblockMessages(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        blockService.unblockMessages(user.id(), id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id:\\d+}/friends")
    public ApiResponse<PageResponse<UserListItem>> friendsOf(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(listService.friendsOf(user, id, Paging.page(page), cap(size)));
    }

    @GetMapping("/{id:\\d+}/followers")
    public ApiResponse<PageResponse<UserListItem>> followers(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(listService.followersOf(user, id, Paging.page(page), cap(size)));
    }

    @GetMapping("/{id:\\d+}/following")
    public ApiResponse<PageResponse<UserListItem>> following(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(listService.followingOf(user, id, Paging.page(page), cap(size)));
    }

    @GetMapping("/{id:\\d+}/mutual-friends")
    public ApiResponse<PageResponse<UserListItem>> mutual(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(listService.mutualFriends(user, id, Paging.page(page), cap(size)));
    }

    /** "Có thể bạn biết": people to add, for new users with an empty feed. */
    @GetMapping("/suggestions")
    public ApiResponse<List<PersonSuggestion>> suggestions(@AuthenticationPrincipal AuthUser user,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(listService.suggestions(user, Math.max(1, Math.min(size, 30))));
    }

    private int cap(int size) { return Paging.size(size, 50); }

    @GetMapping("/me/blocks")
    public ApiResponse<PageResponse<UserListItem>> blocks(@AuthenticationPrincipal AuthUser user,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(blockService.blockedUsers(user.id(), Paging.page(page), cap(size)));
    }

    @GetMapping("/me/chat-blocks")
    public ApiResponse<PageResponse<UserListItem>> chatBlocks(@AuthenticationPrincipal AuthUser user,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(blockService.chatBlockedUsers(user.id(), Paging.page(page), cap(size)));
    }
}