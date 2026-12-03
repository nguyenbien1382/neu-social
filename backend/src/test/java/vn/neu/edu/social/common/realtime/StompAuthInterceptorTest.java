package vn.neu.edu.social.common.realtime;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.JwtService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompAuthInterceptorTest {

    @Mock JwtService jwtService;
    @Mock AccountRepository accountRepository;
    @Mock WebSocketSessionRegistry sessionRegistry;
    @Mock MessageChannel channel;
    @InjectMocks StompAuthInterceptor interceptor;

    private AccountRepository.AuthState state(AccountStatus status, int tokenVersion) {
        return new AccountRepository.AuthState() {
            @Override public AccountStatus getStatus() { return status; }
            @Override public AccountRole getRole() { return AccountRole.USER; }
            @Override public int getTokenVersion() { return tokenVersion; }
        };
    }

    private Message<byte[]> frame(StompCommand cmd, String auth, String dest, String user) {
        StompHeaderAccessor acc = StompHeaderAccessor.create(cmd);
        acc.setLeaveMutable(true);
        acc.setSessionId("sess-1");
        if (auth != null) acc.setNativeHeader("Authorization", auth);
        if (dest != null) acc.setDestination(dest);
        if (user != null) acc.setUser(() -> user);
        return MessageBuilder.createMessage(new byte[0], acc.getMessageHeaders());
    }

    @Test
    void stomp12Frame_withoutToken_isRejected() {
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.STOMP, null, null, null), channel));
    }

    @Test
    void connect_withValidActiveToken_bindsUserAndSession() {
        Claims claims = mock(Claims.class);
        when(jwtService.parse("good")).thenReturn(claims);
        when(claims.get("type", String.class)).thenReturn("access");
        when(claims.getSubject()).thenReturn("42");
        when(claims.get("ver", Integer.class)).thenReturn(1);
        when(accountRepository.findAuthStateById(42L)).thenReturn(Optional.of(state(AccountStatus.ACTIVE, 1)));

        Message<?> out = interceptor.preSend(frame(StompCommand.STOMP, "Bearer good", null, null), channel);

        StompHeaderAccessor acc = StompHeaderAccessor.wrap(out);
        assertNotNull(acc.getUser());
        assertEquals("42", acc.getUser().getName());
        verify(sessionRegistry).bindAccount("sess-1", 42L);
    }

    @Test
    void connect_withRevokedTokenVersion_isRejected() {
        Claims claims = mock(Claims.class);
        when(jwtService.parse("old")).thenReturn(claims);
        when(claims.get("type", String.class)).thenReturn("access");
        when(claims.getSubject()).thenReturn("42");
        when(claims.get("ver", Integer.class)).thenReturn(0);
        when(accountRepository.findAuthStateById(42L)).thenReturn(Optional.of(state(AccountStatus.ACTIVE, 1)));

        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.CONNECT, "Bearer old", null, null), channel));
    }

    @Test
    void subscribe_withoutPrincipal_isRejected() {
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, null, "/user/queue/events", null), channel));
    }

    @Test
    void subscribe_toOtherDestination_isRejected() {
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, null, "/user/queue/other", "42"), channel));
    }

    @Test
    void send_isAlwaysForbidden() {
        assertThrows(MessagingException.class,
                () -> interceptor.preSend(frame(StompCommand.SEND, null, "/app/chat", "42"), channel));
    }
}
