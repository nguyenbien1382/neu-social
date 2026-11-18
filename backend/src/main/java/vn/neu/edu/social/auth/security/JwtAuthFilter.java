package vn.neu.edu.social.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;

import java.io.IOException;
import java.util.List;

/**
 * Validates the Bearer token, then re-reads the account so a locked or
 * deleted account loses access immediately instead of when the token expires.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AccountRepository accountRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtService.parse(header.substring(7));
                Long accountId = Long.valueOf(claims.getSubject());
                // A locked (or deleted) account stays unauthenticated -> 401. The client then tries
                // /auth/refresh, which answers 403 "Tài khoản đã bị khóa", and the client logs out.
                if ("access".equals(claims.get("type", String.class)) && isActive(accountId)) {
                    AuthUser user = new AuthUser(
                            accountId,
                            claims.get("email", String.class),
                            AccountRole.valueOf(claims.get("role", String.class)));

                    var authentication = new UsernamePasswordAuthenticationToken(
                            user, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException e) {
                // Invalid or expired token: stay unauthenticated, Security answers 401
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isActive(Long accountId) {
        return accountRepository.findStatusById(accountId).filter(s -> s == AccountStatus.ACTIVE).isPresent();
    }
}

