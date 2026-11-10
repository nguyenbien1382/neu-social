package vn.neu.edu.social.profile.dto;

public record ProfileResponse(
        Long id,
        String fullName,
        String avatarUrl,
        boolean restricted,       // true: only id, fullName, avatarUrl are filled
        boolean owner,
        String email,             // only for the owner
        String studentCode,
        String bio,
        LookupItem major,
        LookupItem faculty,
        String className,
        Short cohort,
        String visibility) {}
