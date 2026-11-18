package vn.neu.edu.social.chat.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.EditMessageRequest;
import vn.neu.edu.social.chat.dto.ForwardRequest;
import vn.neu.edu.social.chat.dto.MessageResponse;
import vn.neu.edu.social.chat.dto.ReactRequest;
import vn.neu.edu.social.chat.service.MessageActionService;
import vn.neu.edu.social.chat.service.MessageService;
import vn.neu.edu.social.common.ApiResponse;

/** Actions on a single message. Sending and history stay under /api/conversations/{id}/messages. */
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageActionService actionService;
    private final MessageService messageService;

    @PutMapping("/{id:\\d+}")
    public ApiResponse<MessageResponse> edit(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                             @Valid @RequestBody EditMessageRequest req) {
        return ApiResponse.ok(messageService.edit(me, id, req.content()));
    }

    @PostMapping("/{id:\\d+}/recall")
    public ApiResponse<Void> recall(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        actionService.recall(me, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id:\\d+}/hide")
    public ApiResponse<Void> hide(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        actionService.hideForMe(me, id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{id:\\d+}/pin")
    public ApiResponse<Void> pin(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        actionService.pin(me, id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id:\\d+}/pin")
    public ApiResponse<Void> unpin(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        actionService.unpin(me, id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{id:\\d+}/reaction")
    public ApiResponse<Void> react(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                   @Valid @RequestBody ReactRequest req) {
        actionService.react(me, id, req.emoji());
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id:\\d+}/reaction")
    public ApiResponse<Void> unreact(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        actionService.unreact(me, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id:\\d+}/forward")
    public ApiResponse<Void> forward(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                     @Valid @RequestBody ForwardRequest req) {
        messageService.forward(me, id, req);
        return ApiResponse.ok(null);
    }
}
