package vn.neu.edu.social.chat.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.AddMembersRequest;
import vn.neu.edu.social.chat.dto.ChatAvatarRequest;
import vn.neu.edu.social.chat.dto.ChatMemberItem;
import vn.neu.edu.social.chat.dto.ConversationResponse;
import vn.neu.edu.social.chat.dto.CreateGroupChatRequest;
import vn.neu.edu.social.chat.dto.MessageResponse;
import vn.neu.edu.social.chat.dto.MuteRequest;
import vn.neu.edu.social.chat.dto.OpenDirectRequest;
import vn.neu.edu.social.chat.dto.ReadReceipt;
import vn.neu.edu.social.chat.dto.RenameChatRequest;
import vn.neu.edu.social.chat.dto.SendMessageRequest;
import vn.neu.edu.social.chat.service.ConversationService;
import vn.neu.edu.social.chat.service.MessageActionService;
import vn.neu.edu.social.chat.service.MessageService;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;

import java.util.List;

@RestController
@RequestMapping("/api/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;
    private final MessageService messageService;
    private final MessageActionService messageActionService;

    /** requests=true: message requests from people who are not my friends ("Tin nhắn chờ"). */
    @GetMapping
    public ApiResponse<PageResponse<ConversationResponse>> list(@AuthenticationPrincipal AuthUser me,
                                                                @RequestParam(defaultValue = "false") boolean requests,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        // Offset paging: a chat that gets a new message moves to the top, but every message also
        // pushes a realtime event that makes the client refetch the pages it has, so it stays in step
        return ApiResponse.ok(conversationService.list(me, requests, Paging.page(page), Paging.size(size, 50)));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount(@AuthenticationPrincipal AuthUser me) {
        return ApiResponse.ok(conversationService.unreadCount(me));
    }

    @GetMapping("/requests/count")
    public ApiResponse<Long> requestCount(@AuthenticationPrincipal AuthUser me) {
        return ApiResponse.ok(conversationService.requestCount(me));
    }

    @PostMapping("/{id}/accept")
    public ApiResponse<ConversationResponse> acceptRequest(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(conversationService.acceptRequest(me, id));
    }

    @DeleteMapping("/{id}/request")
    public ApiResponse<Void> declineRequest(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.declineRequest(me, id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/reads")
    public ApiResponse<List<ReadReceipt>> reads(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(conversationService.readReceipts(me, id));
    }

    @PostMapping("/{id}/typing")
    public ApiResponse<Void> typing(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.typing(me, id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/messages/search")
    public ApiResponse<CursorPage<MessageResponse>> search(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                           @RequestParam String q,
                                                           @RequestParam(required = false) Long before,
                                                           @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(messageService.search(me, id, q, before, Math.min(Math.max(size, 1), 50)));
    }

    @PostMapping("/direct")
    public ApiResponse<ConversationResponse> openDirect(@AuthenticationPrincipal AuthUser me,
                                                        @Valid @RequestBody OpenDirectRequest req) {
        return ApiResponse.ok(conversationService.openDirect(me, req.accountId()));
    }

    @PostMapping("/group")
    public ApiResponse<ConversationResponse> createGroup(@AuthenticationPrincipal AuthUser me,
                                                         @Valid @RequestBody CreateGroupChatRequest req) {
        return ApiResponse.ok(conversationService.createGroup(me, req));
    }

    @GetMapping("/{id}")
    public ApiResponse<ConversationResponse> get(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(conversationService.get(me, id));
    }

    @PutMapping("/{id}")
    public ApiResponse<ConversationResponse> rename(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                    @Valid @RequestBody RenameChatRequest req) {
        return ApiResponse.ok(conversationService.rename(me, id, req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteGroup(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.deleteGroup(me, id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{id}/avatar")
    public ApiResponse<ConversationResponse> changeAvatar(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                                          @RequestBody ChatAvatarRequest req) {
        return ApiResponse.ok(conversationService.changeAvatar(me, id, req));
    }

    @GetMapping("/{id}/members")
    public ApiResponse<List<ChatMemberItem>> members(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(conversationService.members(me, id));
    }

    @PostMapping("/{id}/members")
    public ApiResponse<Void> addMembers(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                        @Valid @RequestBody AddMembersRequest req) {
        conversationService.addMembers(me, id, req);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id}/members/{accountId}")
    public ApiResponse<Void> removeMember(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                          @PathVariable Long accountId) {
        conversationService.removeMember(me, id, accountId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/leave")
    public ApiResponse<Void> leave(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.leave(me, id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{id}/mute")
    public ApiResponse<Void> mute(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                  @RequestBody MuteRequest req) {
        conversationService.mute(me, id, req.muted());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/clear")
    public ApiResponse<Void> clearDirect(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.clearDirect(me, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/block-messages")
    public ApiResponse<Void> blockDirectMessages(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.blockDirectMessages(me, id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id}/block-messages")
    public ApiResponse<Void> unblockDirectMessages(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.unblockDirectMessages(me, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Void> markRead(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        conversationService.markRead(me, id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/messages")
    public ApiResponse<CursorPage<MessageResponse>> messages(@AuthenticationPrincipal AuthUser me,
                                                             @PathVariable Long id,
                                                             @RequestParam(required = false) Long before,
                                                             @RequestParam(defaultValue = "30") int size) {
        return ApiResponse.ok(messageService.history(me, id, before, Math.min(Math.max(size, 1), 50)));
    }

    @GetMapping("/{id}/pins")
    public ApiResponse<List<MessageResponse>> pins(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ApiResponse.ok(messageActionService.pinned(me, id));
    }

    @PostMapping("/{id}/messages")
    public ApiResponse<MessageResponse> send(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                             @Valid @RequestBody SendMessageRequest req) {
        return ApiResponse.ok(messageService.send(me, id, req));
    }
}
