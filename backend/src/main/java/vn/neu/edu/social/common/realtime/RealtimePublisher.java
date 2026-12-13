package vn.neu.edu.social.common.realtime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

@Component
@RequiredArgsConstructor
@Slf4j
public class RealtimePublisher {

    private final SimpMessagingTemplate messagingTemplate;

    /** Sends the event to each account, after the current transaction commits (decision 4). */
    public void publish(Collection<Long> accountIds, RealtimeEvent event) {
        if (accountIds == null || accountIds.isEmpty()) return;
        List<Long> targets = accountIds.stream().filter(Objects::nonNull).distinct().toList();
        if (targets.isEmpty()) return;
        Runnable send = () -> targets.forEach(id -> {
            try {
                messagingTemplate.convertAndSendToUser(id.toString(), "/queue/events", event);
            } catch (Exception e) {
                log.warn("Realtime push failed for account {}", id, e);   // never break the request
            }
        });

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
