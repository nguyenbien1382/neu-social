package vn.neu.edu.social.common.realtime;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.JwtService;

/**
 * A browser cannot put an Authorization header on the WebSocket handshake, so the token is
 * checked on the STOMP CONNECT frame. The principal name is the account id as a string, so
 * convertAndSendToUser("12", ...) reaches every open tab of account 12.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final AccountRepository accountRepository;
    private final WebSocketSessionRegistry sessionRegistry;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        switch (accessor.getCommand()) {
            case CONNECT, STOMP -> {
                String header = accessor.getFirstNativeHeader("Authorization");
                if (header == null || !header.startsWith("Bearer ")) {
                    throw new MessagingException("Unauthorized");
                }
                try {
                    Claims claims = jwtService.parse(header.substring(7));
                    if (!"access".equals(claims.get("type", String.class))) {
                        throw new MessagingException("Unauthorized");
                    }
                    Long accountId = Long.valueOf(claims.getSubject());
                    Integer ver = claims.get("ver", Integer.class);
                    // A locked, deleted, or token-revoked account cannot (re)connect, same rule as JwtAuthFilter
                    boolean active = accountRepository.findAuthStateById(accountId)
                            .filter(s -> s.getStatus() == AccountStatus.ACTIVE
                                    && (ver == null ? s.getTokenVersion() == 0 : ver == s.getTokenVersion()))
                            .isPresent();
                    if (!active) throw new MessagingException("Unauthorized");
                    String idStr = accountId.toString();
                    accessor.setUser(() -> idStr);      // Principal name = account id
                    sessionRegistry.bindAccount(accessor.getSessionId(), accountId);
                } catch (JwtException | IllegalArgumentException e) {
                    throw new MessagingException("Unauthorized");
                }
            }
            case SUBSCRIBE -> {
                if (accessor.getUser() == null) {
                    throw new MessagingException("Unauthorized");
                }
                String destination = accessor.getDestination();
                if (!"/user/queue/events".equals(destination)) {
                    throw new MessagingException("Forbidden");
                }
            }
            case SEND -> throw new MessagingException("Forbidden");   // clients never send (decision 1)
            case DISCONNECT -> sessionRegistry.unregisterSession(accessor.getSessionId());
            default -> { }
        }
        return message;
    }
}
