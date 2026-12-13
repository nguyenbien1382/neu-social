package vn.neu.edu.social.group.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.group.dto.GroupMemberItem;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.dto.TransferOwnerRequest;
import vn.neu.edu.social.group.dto.InviteCandidate;
import vn.neu.edu.social.group.entity.GroupRole;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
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
        return ApiResponse.ok(membershipService.members(user, groupId, Paging.page(page), Paging.size(size, 50)));
    }

    /** ban=true also keeps them out of the group until unbanned. */
    @DeleteMapping("/members/{accountId:\\d+}")
    public ApiResponse<Void> remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                    @PathVariable Long accountId,
                                    @RequestParam(defaultValue = "false") boolean ban,
                                    @RequestParam(required = false) String reason) {
        membershipService.removeMember(user, groupId, accountId, ban, reason);
        return ApiResponse.ok(null);
    }

    /** Owner only: role MODERATOR or MEMBER. */
    @PutMapping("/members/{accountId:\\d+}/role")
    public ApiResponse<Void> setRole(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                     @PathVariable Long accountId, @Valid @RequestBody RoleRequest req) {
        membershipService.setRole(user, groupId, accountId, req.role());
        return ApiResponse.ok(null);
    }

    public record RoleRequest(@NotNull GroupRole role) {}

    @GetMapping("/bans")
    public ApiResponse<PageResponse<UserListItem>> bans(@AuthenticationPrincipal AuthUser user,
                                                        @PathVariable Long groupId,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(membershipService.bans(user, groupId, Paging.page(page), Paging.size(size, 50)));
    }

    @PostMapping("/bans/{accountId:\\d+}")
    public ApiResponse<Void> ban(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                 @PathVariable Long accountId, @RequestParam(required = false) String reason) {
        membershipService.ban(user, groupId, accountId, reason);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/bans/{accountId:\\d+}")
    public ApiResponse<Void> unban(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                   @PathVariable Long accountId) {
        membershipService.unban(user, groupId, accountId);
        return ApiResponse.ok(null);
    }

    // ---------- invitations ----------

    public record InviteRequest(@NotEmpty @Size(max = 50) List<@NotNull Long> accountIds) {}

    /** Returns how many people were actually invited (members, banned people... are skipped). */
    @PostMapping("/invites")
    public ApiResponse<Integer> invite(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId,
                                       @Valid @RequestBody InviteRequest req) {
        return ApiResponse.ok(membershipService.invite(user, groupId, req.accountIds()));
    }

    @GetMapping("/invite-candidates")
    public ApiResponse<List<InviteCandidate>> inviteCandidates(@AuthenticationPrincipal AuthUser user,
                                                               @PathVariable Long groupId) {
        return ApiResponse.ok(membershipService.inviteCandidates(user, groupId));
    }

    @PostMapping("/invites/accept")
    public ApiResponse<GroupResponse> acceptInvite(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId) {
        return ApiResponse.ok(membershipService.acceptInvite(user, groupId));
    }

    @DeleteMapping("/invites")
    public ApiResponse<Void> declineInvite(@AuthenticationPrincipal AuthUser user, @PathVariable Long groupId) {
        membershipService.declineInvite(user, groupId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/requests")
    public ApiResponse<PageResponse<UserListItem>> requests(@AuthenticationPrincipal AuthUser user,
                                                            @PathVariable Long groupId,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(membershipService.requests(user, groupId, Paging.page(page), Paging.size(size, 50)));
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
