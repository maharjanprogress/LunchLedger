package com.progress.lunchledger.auth;

import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the default client account (progress / progress) on first start. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeedClientInitializer implements ApplicationRunner {

    private final AppProperties props;
    private final UserRepository users;
    private final AccountService accounts;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        AppProperties.Seed seed = props.seed();
        if (seed == null || seed.username() == null || seed.username().isBlank()) {
            return;
        }
        if (users.existsByUsernameIgnoreCase(seed.username())) {
            return;
        }
        accounts.createUser(seed.username(), seed.email().toLowerCase(), seed.fullName(),
                passwordEncoder.encode(seed.password()), null);
        log.info("Seeded default client account '{}'", seed.username());
    }
}
