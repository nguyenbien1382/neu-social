package vn.neu.edu.social.auth.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.auth.dto.ChangePasswordRequest;
import vn.neu.edu.social.auth.dto.DeleteAccountRequest;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.auth.service.AccountDeletionService;
import vn.neu.edu.social.auth.service.AuthService;
import vn.neu.edu.social.common.ApiResponse;

/** Account settings of the logged-in user. */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class AccountController {

    private final AuthService authService;
    private final AccountDeletionService deletionService;

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal AuthUser me,
                                           @Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(me.id(), req);
        return ApiResponse.ok(null);
    }

    /** POST rather than DELETE: the request carries the password. */
    @PostMapping("/delete")
    public ApiResponse<Void> deleteAccount(@AuthenticationPrincipal AuthUser me,
                                          @Valid @RequestBody DeleteAccountRequest req) {
        deletionService.delete(me, req.password());
        return ApiResponse.ok(null);
    }
}
