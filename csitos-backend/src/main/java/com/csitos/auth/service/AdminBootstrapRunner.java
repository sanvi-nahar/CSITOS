package com.csitos.auth.service;

import com.csitos.user.entity.Role;
import com.csitos.user.entity.User;
import com.csitos.user.repository.UserRepository;
import java.util.Locale;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first administrator only when explicitly invoked with --bootstrap-admin. */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!args.containsOption("bootstrap-admin")) {
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            throw new IllegalStateException("Administrator bootstrap refused: an ADMIN account already exists");
        }

        String fullName = requiredEnvironment("CSITOS_BOOTSTRAP_ADMIN_NAME");
        String email = requiredEnvironment("CSITOS_BOOTSTRAP_ADMIN_EMAIL").trim().toLowerCase(Locale.ROOT);
        String password = requiredEnvironment("CSITOS_BOOTSTRAP_ADMIN_PASSWORD");
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalStateException("Administrator bootstrap refused: the email is already registered");
        }

        userRepository.saveAndFlush(new User(fullName.trim(), email,
                passwordEncoder.encode(password), Role.ADMIN));
    }

    private String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Administrator bootstrap requires " + name);
        }
        return value;
    }
}
