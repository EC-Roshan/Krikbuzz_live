package com.krikbuzz.live.auth;

import com.krikbuzz.live.config.AdminBootstrapProperties;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AdminBootstrapProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AdminBootstrapRunner(
            AdminBootstrapProperties properties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = AuthService.normalizeEmail(properties.email());
        String password = properties.password();
        if (email.isBlank() || password == null || password.isBlank()) {
            log.warn("ADMIN_EMAIL or ADMIN_PASSWORD not configured; skipping admin user bootstrap");
            return;
        }
        if (userRepository.existsByEmail(email)) {
            return;
        }
        String name = (properties.name() == null || properties.name().isBlank())
                ? "Match Admin"
                : properties.name().trim();

        User admin = new User(
                UUID.randomUUID(),
                email,
                name,
                passwordEncoder.encode(password),
                Role.ADMIN,
                clock.instant()
        );
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account");
    }
}
