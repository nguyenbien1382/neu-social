package vn.neu.edu.social.group.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.neu.edu.social.group.entity.GroupPrivacy;

public record GroupRequest(
        @NotBlank @Size(min = 3, max = 150) String name,
        @Size(max = 5000) String description,
        Long courseId,
        Long majorId,
        @Min(1) @Max(99) Short cohort,
        @NotNull GroupPrivacy privacy,
        boolean requiresApproval,
        Long avatarFileId) {}                   // null = keep the current avatar
