package vn.neu.edu.social.auth.security;

import vn.neu.edu.social.auth.entity.AccountRole;

/** Principal placed in the SecurityContext for authenticated requests. */
public record AuthUser(Long id, String email, AccountRole role) {}
