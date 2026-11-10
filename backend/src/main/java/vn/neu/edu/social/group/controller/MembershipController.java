package vn.neu.edu.social.group.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.dto.GroupMemberItem;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.dto.TransferOwnerRequest;
import vn.neu.edu.social.group.service.MembershipService;
import vn.neu.edu.social.social.dto.UserListItem;

@RestController
@RequestMapping("/api/groups/{groupId:\\d+}")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipService membershipService;

    @PostMapping("/join")
    public ApiResponse<GroupResponse> join(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId) {
        return ApiResponse.ok(membershipService.join(user, groupId));
    }

    /** Leave the group, or cancel a pending request. */
    @DeleteMapping("/membership")
    public ApiResponse<Void> leave(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId) {
        membershipService.leave(user, groupId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/members")
    public ApiResponse<PageResponse<GroupMemberItem>> members(@AuthenticationPrincipal AuthUser user,
                                                              @PathVariable Long groupId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(membershipService.members(user, groupId, page, Math.max(1, Math.min(size, 50))));
    }

    @DeleteMapping("/members/{accountId:\\d+}")
    public ApiResponse<Void> remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                    @PathVariable Long accountId) {
        membershipService.removeMember(user, groupId, accountId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/requests")
    public ApiResponse<PageResponse<UserListItem>> requests(@AuthenticationPrincipal AuthUser user,
                                                            @PathVariable Long groupId,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(membershipService.requests(user, groupId, page, Math.max(1, Math.min(size, 50))));
    }

    @PostMapping("/requests/{accountId:\\d+}/approve")
    public ApiResponse<Void> approve(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                     @PathVariable Long accountId) {
        membershipService.approve(user, groupId, accountId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/requests/{accountId:\\d+}")
    public ApiResponse<Void> reject(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                    @PathVariable Long accountId) {
        membershipService.reject(user, groupId, accountId);
        return ApiResponse.ok(null);
    }

    @PutMapping("/owner")
    public ApiResponse<Void> transfer(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                      @Valid @RequestBody TransferOwnerRequest req) {
        membershipService.transferOwnership(user, groupId, req.accountId());
        return ApiResponse.ok(null);
    }
}
