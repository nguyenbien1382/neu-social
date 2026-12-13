package vn.neu.edu.social.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.*;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.entity.ProfileVisibility;
import vn.neu.edu.social.profile.repository.ProfileRepository;

/** Creates the first admin from app.admin.* when configured and not yet present. */
@Component
@RequiredArgsConstructor
public class AdminInitializer implements CommandLineRunner {

    private final AccountRepository accountRepository;
    private final ProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(String... args) {
        if (adminEmail == null || adminEmail.isBlank()
                || adminPassword == null || adminPassword.isBlank()) {
            return;
        }
        String email = adminEmail.trim().toLowerCase();
        if (accountRepository.existsByEmail(email)) {
            return;
        }
        Account admin = new Account();
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setRole(AccountRole.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        accountRepository.save(admin);

        Profile profile = new Profile();
        profile.setAccount(admin);
        profile.setFullName("Quản trị viên");
        profileRepository.save(profile);
    }
}

