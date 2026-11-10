package vn.neu.edu.social.profile.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.social.service.SocialGuard;

@Component
@RequiredArgsConstructor
public class ProfileAccessPolicy {

    private final SocialGuard socialGuard;

    /** true: the viewer must get 404 (account not active, or the owner blocked the viewer). */
    public boolean isHidden(AuthUser viewer, Profile profile) {
        if (isOwnerOrAdmin(viewer, profile)) return false;
        return profile.getAccount().getStatus() != AccountStatus.ACTIVE
                || socialGuard.hasBlocked(profile.getAccountId(), viewer.id());
    }

    public boolean canViewFull(AuthUser viewer, Profile profile) {
        if (isOwnerOrAdmin(viewer, profile)) return true;
        if (socialGuard.hasBlocked(viewer.id(), profile.getAccountId())) return false;   // I blocked them
        return switch (profile.getVisibility()) {
            case PUBLIC -> true;
            case FRIENDS -> socialGuard.areFriends(viewer.id(), profile.getAccountId());
            case PRIVATE -> false;
        };
    }

    private boolean isOwnerOrAdmin(AuthUser viewer, Profile profile) {
        return viewer.id().equals(profile.getAccountId()) || viewer.role() == AccountRole.ADMIN;

    }
}
