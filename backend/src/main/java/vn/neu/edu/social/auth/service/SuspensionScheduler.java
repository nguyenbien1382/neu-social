package vn.neu.edu.social.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.repository.AccountRepository;

import java.time.LocalDateTime;

/** Opens temporarily suspended accounts again once their time is up (checked every minute). */
@Component
@RequiredArgsConstructor
@Slf4j
public class SuspensionScheduler {

    private final AccountRepository accountRepository;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void liftEndedSuspensions() {
        int lifted = accountRepository.unlockExpired(LocalDateTime.now());
        if (lifted > 0) log.info("Lifted {} ended suspension(s)", lifted);
    }
}
