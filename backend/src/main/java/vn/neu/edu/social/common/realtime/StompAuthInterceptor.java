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

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        switch (accessor.getCommand()) {
            case CONNECT -> {
                String header = accessor.getFirstNativeHeader("Authorization");
                if (header == null || !header.startsWith("Bearer ")) {
                    throw new MessagingException("Unauthorized");
                }
                try {
                    Claims claims = jwtService.parse(header.substring(7));
                    if (!"access".equals(claims.get("type", String.class))) {
                        throw new MessagingException("Unauthorized");
                    }
                    String accountId = claims.getSubject();
                    // A locked account cannot (re)connect, same rule as JwtAuthFilter
                    boolean active = accountRepository.findStatusById(Long.valueOf(accountId))
                            .filter(s -> s == AccountStatus.ACTIVE).isPresent();
                    if (!active) throw new MessagingException("Unauthorized");
                    accessor.setUser(() -> accountId);      // Principal name = account id
                } catch (JwtException | IllegalArgumentException e) {
                    throw new MessagingException("Unauthorized");
                }
            }
            case SUBSCRIBE -> {
                String destination = accessor.getDestination();
                if (destination == null || !destination.startsWith("/user/queue/")) {
                    throw new MessagingException("Forbidden");
                }
            }
            case SEND -> throw new MessagingException("Forbidden");   // clients never send (decision 1)
            default -> { }
        }
        return message;
    }
}
