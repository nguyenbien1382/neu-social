package vn.neu.edu.social.common.realtime;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks live WebSocket sessions per account so locking, suspending, deleting an account or
 * changing its password immediately terminates open realtime connections.
 */
@Component
@Slf4j
public class WebSocketSessionRegistry {

    private final ConcurrentHashMap<String, WebSocketSession> sessionsById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> accountBySession = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Set<String>> sessionsByAccount = new ConcurrentHashMap<>();

    public void registerSession(WebSocketSession session) {
        sessionsById.put(session.getId(), session);
    }

    public void bindAccount(String sessionId, Long accountId) {
        if (sessionId == null || accountId == null) return;
        Long prev = accountBySession.put(sessionId, accountId);
        if (prev != null && !prev.equals(accountId)) {
            removeFromAccount(prev, sessionId);
        }
        sessionsByAccount.compute(accountId, (k, set) -> {
            Set<String> target = (set != null) ? set : ConcurrentHashMap.newKeySet();
            target.add(sessionId);
            return target;
        });
    }

    public void unregisterSession(String sessionId) {
        if (sessionId == null) return;
        sessionsById.remove(sessionId);
        Long accountId = accountBySession.remove(sessionId);
        if (accountId != null) {
            removeFromAccount(accountId, sessionId);
        }
    }

    /** Closes every open WebSocket session for the account after the current transaction commits. */
    public void disconnectAccount(Long accountId) {
        if (accountId == null) return;
        Runnable closeAll = () -> closeNow(accountId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    closeAll.run();
                }
            });
        } else {
            closeAll.run();
        }
    }

    private void closeNow(Long accountId) {
        Set<String> ids = sessionsByAccount.remove(accountId);
        if (ids == null || ids.isEmpty()) return;
        for (String id : Set.copyOf(ids)) {
            accountBySession.remove(id);
            WebSocketSession session = sessionsById.remove(id);
            if (session != null && session.isOpen()) {
                try {
                    session.close(CloseStatus.POLICY_VIOLATION);
                } catch (IOException e) {
                    log.debug("Failed to close WebSocket session {} for account {}", id, accountId, e);
                }
            }
        }
    }

    private void removeFromAccount(Long accountId, String sessionId) {
        sessionsByAccount.computeIfPresent(accountId, (k, set) -> {
            set.remove(sessionId);
            return set.isEmpty() ? null : set;
        });
    }
}
