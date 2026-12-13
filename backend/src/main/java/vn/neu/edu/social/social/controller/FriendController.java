package vn.neu.edu.social.social.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.service.FriendshipService;

@RestController
@RequestMapping("/api/friends")
@RequiredArgsConstructor
public class FriendController {

    private final FriendshipService friendshipService;

    @GetMapping
    public ApiResponse<PageResponse<UserListItem>> friends(@AuthenticationPrincipal AuthUser user,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(friendshipService.friends(user.id(), Paging.page(page), cap(size)));
    }

    @GetMapping("/requests/incoming")
    public ApiResponse<PageResponse<UserListItem>> incoming(@AuthenticationPrincipal AuthUser user,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(friendshipService.incoming(user.id(), Paging.page(page), cap(size)));
    }

    @GetMapping("/requests/outgoing")
    public ApiResponse<PageResponse<UserListItem>> outgoing(@AuthenticationPrincipal AuthUser user,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(friendshipService.outgoing(user.id(), Paging.page(page), cap(size)));
    }

    @PostMapping("/requests/{userId:\\d+}")
    public ApiResponse<Void> send(@AuthenticationPrincipal AuthUser user, @PathVariable Long userId) {
        friendshipService.sendRequest(user.id(), userId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/requests/{userId:\\d+}")
    public ApiResponse<Void> cancel(@AuthenticationPrincipal AuthUser user, @PathVariable Long userId) {
        friendshipService.cancelRequest(user.id(), userId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/requests/{userId:\\d+}/accept")
    public ApiResponse<Void> accept(@AuthenticationPrincipal AuthUser user, @PathVariable Long userId) {
        friendshipService.accept(user.id(), userId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/requests/{userId:\\d+}/reject")
    public ApiResponse<Void> reject(@AuthenticationPrincipal AuthUser user, @PathVariable Long userId) {
        friendshipService.reject(user.id(), userId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{userId:\\d+}")
    public ApiResponse<Void> unfriend(@AuthenticationPrincipal AuthUser user, @PathVariable Long userId) {
        friendshipService.unfriend(user.id(), userId);
        return ApiResponse.ok(null);
    }

    private int cap(int size) { return Math.max(1, Math.min(size, 50)); }
}
