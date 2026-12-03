package vn.neu.edu.social.notification.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import vn.neu.edu.social.notification.dto.NotificationSetting;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.notification.dto.NotificationResponse;
import vn.neu.edu.social.notification.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ApiResponse<CursorPage<NotificationResponse>> list(@AuthenticationPrincipal AuthUser me,
                                                              @RequestParam(required = false) Long before,
                                                              @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(notificationService.list(me.id(), before, Math.min(Math.max(size, 1), 50)));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount(@AuthenticationPrincipal AuthUser me) {
        return ApiResponse.ok(notificationService.unreadCount(me.id()));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Void> markRead(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        notificationService.markRead(me.id(), id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> markAllRead(@AuthenticationPrincipal AuthUser me) {
        notificationService.markAllRead(me.id());
        return ApiResponse.ok(null);
    }

    @GetMapping("/settings")
    public ApiResponse<List<NotificationSetting>> settings(@AuthenticationPrincipal AuthUser me) {
        return ApiResponse.ok(notificationService.settings(me.id()));
    }

    @PutMapping("/settings")
    public ApiResponse<List<NotificationSetting>> updateSettings(
            @AuthenticationPrincipal AuthUser me,
            @RequestBody @Size(max = 20) List<@NotNull @Valid NotificationSetting> changes) {
        return ApiResponse.ok(notificationService.updateSettings(me.id(), changes));
    }
}
