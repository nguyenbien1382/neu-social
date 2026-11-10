package vn.neu.edu.social.profile.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.profile.dto.ProfileResponse;
import vn.neu.edu.social.profile.dto.UpdateProfileRequest;
import vn.neu.edu.social.profile.service.ProfileService;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/me/profile")
    public ApiResponse<ProfileResponse> myProfile(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(profileService.getMyProfile(user));
    }

    @PutMapping("/me/profile")
    public ApiResponse<ProfileResponse> updateMyProfile(@AuthenticationPrincipal AuthUser user,
                                                        @Valid @RequestBody UpdateProfileRequest req) {
        return ApiResponse.ok(profileService.updateMyProfile(user, req));
    }

    @GetMapping("/{id:\\d+}")
    public ApiResponse<ProfileResponse> profile(@PathVariable Long id,
                                                @AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(profileService.getProfile(id, user));
    }
}