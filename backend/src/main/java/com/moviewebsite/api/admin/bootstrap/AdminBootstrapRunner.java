package com.moviewebsite.api.admin.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Runs the admin bootstrap once at startup (FR-017). Never stops the application from starting,
 * and never logs the configured email or a user ID.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AdminBootstrapService bootstrapService;
    private final String configuredEmail;

    public AdminBootstrapRunner(
            AdminBootstrapService bootstrapService,
            @Value("${app.admin.bootstrap-email:}") String configuredEmail) {
        this.bootstrapService = bootstrapService;
        this.configuredEmail = configuredEmail;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            switch (bootstrapService.bootstrap(configuredEmail)) {
                case NOT_CONFIGURED -> { /* nothing configured: stay silent */ }
                case NO_MATCHING_ACCOUNT -> log.warn("Admin bootstrap skipped: no matching account");
                case ACCOUNT_NOT_ACTIVE -> log.warn("Admin bootstrap skipped: account is not active");
                case ALREADY_ADMIN -> log.info("Admin bootstrap: account already ADMIN");
                case PROMOTED -> log.info("Admin bootstrap: account promoted to ADMIN");
            }
        } catch (RuntimeException ex) {
            log.warn("Admin bootstrap failed: {}", ex.getClass().getSimpleName());
        }
    }
}
