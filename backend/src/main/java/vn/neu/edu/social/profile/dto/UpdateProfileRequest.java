package vn.neu.edu.social.profile.dto;

import jakarta.validation.constraints.*;
import vn.neu.edu.social.profile.entity.ProfileVisibility;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String fullName,
        @Size(max = 500) String bio,
        Long majorId,                         // null clears the major
        @Size(max = 50) String className,
        @Min(1) @Max(99) Short cohort,
        @NotNull ProfileVisibility visibility,
        Long avatarFileId) {}                 // null keeps the current avatar
