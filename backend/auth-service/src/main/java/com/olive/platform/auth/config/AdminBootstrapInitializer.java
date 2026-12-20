package com.olive.platform.auth.config;

import com.olive.platform.auth.entity.Role;
import com.olive.platform.auth.entity.User;
import com.olive.platform.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminFullName;

    public AdminBootstrapInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.enabled:true}") boolean enabled,
            @Value("${app.bootstrap.admin.email:admin@olive-platform.ma}") String adminEmail,
            @Value("${app.bootstrap.admin.password:Admin@2026!}") String adminPassword,
            @Value("${app.bootstrap.admin.full-name:Administrateur Plateforme}") String adminFullName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminFullName = adminFullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        if (!userRepository.existsByEmailIgnoreCase(adminEmail)) {
            User admin = new User(
                    adminFullName,
                    adminEmail.trim().toLowerCase(),
                    passwordEncoder.encode(adminPassword),
                    Role.ROLE_ADMIN,
                    true
            );
            userRepository.save(admin);
            log.info("Provisioned initial administrator account: {}", admin.getEmail());
        }
    }
}
