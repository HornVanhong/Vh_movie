package com.moviewebsite.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.moviewebsite.api.admin.bootstrap.AdminBootstrapRunner;
import com.moviewebsite.api.admin.bootstrap.AdminBootstrapService;
import com.moviewebsite.api.admin.bootstrap.AdminBootstrapService.Outcome;
import com.moviewebsite.api.audit.service.AuditLogService;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** TC-071 (FR-017): no promotion or audit in the skip cases, no exception, no email or ID in logs. */
@ExtendWith(OutputCaptureExtension.class)
class AdminBootstrapRunnerUnitTest {

    private static final String EMAIL = "secret.person@example.com";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private final AdminBootstrapService service = new AdminBootstrapService(userRepository, auditLogService);

    @Test
    void unsetOrBlankDoesNothing_TC071() {
        assertThat(service.bootstrap(null)).isEqualTo(Outcome.NOT_CONFIGURED);
        assertThat(service.bootstrap("   ")).isEqualTo(Outcome.NOT_CONFIGURED);
        verifyNoInteractions(userRepository, auditLogService);
    }

    @Test
    void noMatchAndSuspendedAreSkippedWithoutPersonalDataInLogs_TC071(CapturedOutput output) {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        new AdminBootstrapRunner(service, EMAIL).run(null);

        UserEntity suspended = user(UserStatus.SUSPENDED);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(suspended));
        assertThat(service.bootstrap(EMAIL)).isEqualTo(Outcome.ACCOUNT_NOT_ACTIVE);
        new AdminBootstrapRunner(service, EMAIL).run(null);

        verify(userRepository, never()).promoteToAdminIfUser(any(), any());
        verifyNoInteractions(auditLogService);
        assertThat(output.getAll())
                .contains("Admin bootstrap skipped: no matching account")
                .contains("Admin bootstrap skipped: account is not active")
                .doesNotContain(EMAIL)
                .doesNotContain("secret.person")
                .doesNotContain(suspended.getId().toString());
    }

    @Test
    void repositoryFailureNeverEscapesOrLeaks_TC071(CapturedOutput output) {
        when(userRepository.findByEmail(any())).thenThrow(new IllegalStateException("db down for " + EMAIL));

        assertThatNoException().isThrownBy(() -> new AdminBootstrapRunner(service, EMAIL).run(null));

        verifyNoInteractions(auditLogService);
        assertThat(output.getAll())
                .contains("Admin bootstrap failed: IllegalStateException")
                .doesNotContain(EMAIL);
    }

    private static UserEntity user(UserStatus status) {
        return new UserEntity(UUID.randomUUID(), EMAIL, "Secret", "$2a$12$x", UserRole.USER, status,
                Instant.now(), Instant.now());
    }
}
